package com.upbunify.service;

import com.upbunify.dto.AttachmentDto;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.model.Account;
import com.upbunify.model.Post;
import com.upbunify.model.Attachment;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.AttachmentRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Fișierele materialelor (architecture §8.2): se urcă pe rând, înainte de publicare, apoi postarea le leagă.
 * Doar documente: pozele trec prin câmpul de imagine al postării, care le reîncodează și le scoate datele GPS.
 */
@Service
public class AttachmentService {

    static final long MAX_FILE_BYTES = 10L * 1024 * 1024;
    static final int MAX_PER_POST = 5;
    // shortcut: plafoane fixe pe măsura Supabase Free (1 GB, împreună cu pozele); se ridică pe un plan plătit.
    static final long MAX_DAILY_BYTES_PER_ACCOUNT = 50L * 1024 * 1024;
    static final long MAX_TOTAL_BYTES = 500L * 1024 * 1024;
    static final Duration DOWNLOAD_LINK_LIFE = Duration.ofMinutes(5);
    static final Duration UNUSED_UPLOAD_LIFE = Duration.ofHours(24);
    static final int MAX_NAME_LENGTH = 150;
    static final String ALLOWED = "Only PDF, Word (.docx), PowerPoint (.pptx), Excel (.xlsx) and ZIP files can be attached";

    private static final byte[] PDF_START = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    // DOCX, PPTX și XLSX sunt arhive ZIP: conținutul le deosebește doar de alte tipuri, extensia le deosebește între ele.
    private static final byte[] ZIP_START = {'P', 'K', 3, 4};
    private static final Map<String, String> ZIP_TYPES = Map.of(
            ".docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            ".pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            ".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            ".zip", "application/zip");
    private static final Logger LOGGER = LoggerFactory.getLogger(AttachmentService.class);

    private final AttachmentRepository attachmentRepository;
    private final AccountRepository accountRepository;
    private final PostRepository postRepository;
    private final PermissionService permissionService;
    private final FastContentFilterService contentFilterService;
    private final StorageService storage;

    public AttachmentService(AttachmentRepository attachmentRepository, AccountRepository accountRepository,
                             PostRepository postRepository, PermissionService permissionService,
                             FastContentFilterService contentFilterService,
                             @Qualifier("materialStorage") StorageService storage) {
        this.attachmentRepository = attachmentRepository;
        this.accountRepository = accountRepository;
        this.postRepository = postRepository;
        this.permissionService = permissionService;
        this.contentFilterService = contentFilterService;
        this.storage = storage;
    }

    /** Verifică fișierul după conținut, nu după ce spune browserul, îl salvează în bucket-ul privat și îl înregistrează. */
    public Attachment upload(MultipartFile file, String username) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("The file is empty");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("Files can be at most 10 MB");
        }
        String name = safeName(contentFilterService.sanitize(file.getOriginalFilename() == null ? "" : file.getOriginalFilename()));
        String mimeType;
        try (InputStream input = file.getInputStream()) {
            mimeType = mimeType(name, input.readNBytes(8));
        } catch (IOException exception) {
            throw new IllegalArgumentException("The file could not be read", exception);
        }
        Account owner = accountRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));
        // shortcut: două urcări simultane pot trece amândouă de plafon; la un demo depășirea e de cel mult câțiva MB.
        if (attachmentRepository.sumSizeByOwnerSince(owner.getId(), Instant.now().minus(Duration.ofDays(1)))
                + file.getSize() > MAX_DAILY_BYTES_PER_ACCOUNT) {
            throw new IllegalArgumentException("You can upload at most 50 MB of files a day");
        }
        if (attachmentRepository.sumSize() + file.getSize() > MAX_TOTAL_BYTES) {
            throw new IllegalArgumentException("The file storage of the demo is full");
        }

        String key = "materials/" + UUID.randomUUID() + extension(name);
        try (InputStream input = file.getInputStream()) {
            storage.store(key, input, file.getSize(), mimeType);
        } catch (IOException exception) {
            throw new IllegalArgumentException("The file could not be read", exception);
        }
        try {
            Attachment saved = attachmentRepository.save(new Attachment(owner.getId(), key, name, mimeType, file.getSize()));
            LOGGER.info("Attachment {} uploaded by {}", saved.getId(), username);
            return saved;
        } catch (RuntimeException exception) {
            storage.deleteLater(key);
            throw exception;
        }
    }

    /** Rulează în tranzacția care salvează postarea: dacă un fișier lipsește sau e deja folosit, postarea nu se salvează. */
    public void link(UUID postId, List<UUID> ids, Long ownerId) {
        if (!ids.isEmpty() && attachmentRepository.linkToPost(postId, ids, ownerId) != ids.size()) {
            throw new IllegalArgumentException("Some files are missing, belong to someone else or are already in a post");
        }
    }

    @Transactional(readOnly = true)
    public Map<UUID, List<AttachmentDto>> forPosts(Collection<UUID> postIds) {
        return attachmentRepository.findByPostIdInOrderByCreatedAtAsc(postIds).stream()
                .collect(Collectors.groupingBy(Attachment::getPostId,
                        Collectors.mapping(AttachmentDto::of, Collectors.toList())));
    }

    /**
     * Doar fișierele unei postări: la ștergerea postării pleacă și rândurile, deci și linkul. Pe ale unei postări
     * ascunse le mai iau doar autorul și moderatorii; pe ale uneia scoase, nimeni.
     */
    @Transactional(readOnly = true)
    public String downloadUrl(UUID id, String username) {
        Attachment attachment = attachmentRepository.findById(id)
                .filter(found -> found.getPostId() != null)
                .orElseThrow(() -> new ResourceNotFoundException("File not found: " + id));
        Post post = postRepository.findById(attachment.getPostId()).orElseThrow();
        if (!post.isPublished()) {
            Account viewer = username == null ? null : accountRepository.findByUsername(username).orElse(null);
            if (!permissionService.canSee(viewer, post)) {
                throw new ResourceNotFoundException("File not found: " + id);
            }
        }
        return storage.downloadUrl(attachment.getObjectKey(), attachment.getOriginalName(), DOWNLOAD_LINK_LIFE);
    }

    /** În tranzacția ștergerii: rândurile pleacă acum, fișierele după commit. */
    public void deleteForPost(UUID postId) {
        attachmentRepository.deleteByPostIdReturningKeys(postId).forEach(storage::deleteLater);
    }

    public void deleteForOwner(Long ownerId) {
        attachmentRepository.deleteByOwnerIdReturningKeys(ownerId).forEach(storage::deleteLater);
    }

    // Zilnic la 03:30: ce s-a urcat și n-a ajuns într-o postare în 24 de ore pleacă din DB și din storage.
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void deleteUnusedUploads() {
        List<String> keys = attachmentRepository.deleteUnusedReturningKeys(Instant.now().minus(UNUSED_UPLOAD_LIFE));
        keys.forEach(storage::deleteLater);
        if (!keys.isEmpty()) {
            LOGGER.info("Deleted {} unused uploads", keys.size());
        }
    }

    /** Tipul după primii bytes, care trebuie să se potrivească cu extensia. */
    static String mimeType(String name, byte[] head) {
        String extension = extension(name);
        if (extension.equals(".pdf") && startsWith(head, PDF_START)) {
            return "application/pdf";
        }
        if (ZIP_TYPES.containsKey(extension) && startsWith(head, ZIP_START)) {
            return ZIP_TYPES.get(extension);
        }
        throw new IllegalArgumentException(ALLOWED);
    }

    /** Numele arătat altora: fără cale, fără caractere de control, cel mult 150 de caractere (păstrează extensia). */
    static String safeName(String original) {
        String name = original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1)
                .replaceAll("[^\\p{L}\\p{N} ._()-]", "_")
                .strip();
        int[] codePoints = name.codePoints().toArray();
        return codePoints.length <= MAX_NAME_LENGTH ? name
                : new String(codePoints, codePoints.length - MAX_NAME_LENGTH, MAX_NAME_LENGTH);
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
    }

    private static boolean startsWith(byte[] head, byte[] start) {
        return head.length >= start.length && Arrays.equals(head, 0, start.length, start, 0, start.length);
    }
}
