package com.upbunify.service;

import com.upbunify.dto.ModerationDto.LogEntry;
import com.upbunify.dto.ModerationDto.QueueItem;
import com.upbunify.dto.ModerationDto.ReportRequest;
import com.upbunify.dto.ModerationDto.TargetType;
import com.upbunify.dto.PageResponse;
import com.upbunify.exception.AlreadyReportedException;
import com.upbunify.exception.ForbiddenException;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.model.Account;
import com.upbunify.model.ContentStatus;
import com.upbunify.model.Faculty;
import com.upbunify.model.Moderatable;
import com.upbunify.model.ModerationAction;
import com.upbunify.model.ModerationActionType;
import com.upbunify.model.Post;
import com.upbunify.model.Report;
import com.upbunify.model.ReportStatus;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.ModerationActionRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.ReportRepository;
import com.upbunify.repository.SubredditRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Rapoartele și deciziile moderatorilor (architecture §8.4, userflow §8 și §11.2). Ținta se citește blocată până la
 * commit, ca un raport și o decizie simultane pe aceeași țintă să nu schimbe de două ori starea sau post_count.
 * Autorul e notificat după commit, ca la comentarii.
 */
@Service
public class ModerationService {

    /** De la atâtea rapoarte deschise, ținta se ascunde singură până o vede un moderator (decis pe 13 dec: 10, nu 5). */
    static final int AUTO_HIDE_REPORTS = 10;
    /** Doar conturile mai vechi intră în prag: altfel 10 conturi făcute pe loc (Inbox demo) ar ascunde orice. */
    static final Duration REPORTER_MIN_AGE = Duration.ofDays(3);
    static final int LOG_PAGE_SIZE = 20;
    private static final Logger LOGGER = LoggerFactory.getLogger(ModerationService.class);

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final AccountRepository accountRepository;
    private final ReportRepository reportRepository;
    private final ModerationActionRepository moderationActionRepository;
    private final SubredditRepository subredditRepository;
    private final FacultyRepository facultyRepository;
    private final PermissionService permissionService;
    private final NotificationService notificationService;
    private final ImageUploadService imageUploadService;
    private final AttachmentService attachmentService;
    private final TransactionTemplate transactionTemplate;

    public ModerationService(PostRepository postRepository, CommentRepository commentRepository,
                             AccountRepository accountRepository, ReportRepository reportRepository,
                             ModerationActionRepository moderationActionRepository,
                             SubredditRepository subredditRepository, FacultyRepository facultyRepository,
                             PermissionService permissionService,
                             NotificationService notificationService, ImageUploadService imageUploadService,
                             AttachmentService attachmentService, PlatformTransactionManager transactionManager) {
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.accountRepository = accountRepository;
        this.reportRepository = reportRepository;
        this.moderationActionRepository = moderationActionRepository;
        this.subredditRepository = subredditRepository;
        this.facultyRepository = facultyRepository;
        this.permissionService = permissionService;
        this.notificationService = notificationService;
        this.imageUploadService = imageUploadService;
        this.attachmentService = attachmentService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /** Oricine e logat, și din altă facultate; nu propriul conținut și nu de două ori. */
    public void report(ReportRequest request, String username) {
        Long hidden = transactionTemplate.execute(status -> {
            Account reporter = account(username);
            permissionService.requireActive(reporter);
            Moderatable target = lockTarget(request.targetType(), request.targetId());
            if (target.isDeleted() || !target.isPublished()) {
                throw new IllegalArgumentException("This " + noun(target) + " is no longer public, so it cannot be reported");
            }
            if (target.isAuthoredBy(reporter)) {
                throw new IllegalArgumentException("You cannot report your own " + noun(target));
            }
            if (target instanceof Post
                    ? reportRepository.existsByReporter_IdAndPost_Id(reporter.getId(), target.getId())
                    : reportRepository.existsByReporter_IdAndComment_Id(reporter.getId(), target.getId())) {
                throw new AlreadyReportedException("You already reported this " + noun(target));
            }
            reportRepository.save(new Report(reporter, target, request.reason(), trimmed(request.details())));
            LOGGER.info("{} {} reported for {} by {}", noun(target), target.getId(), request.reason(), username);

            LocalDateTime oldEnough = LocalDateTime.now().minus(REPORTER_MIN_AGE);
            long open = target instanceof Post
                    ? reportRepository.countByPost_IdAndStatusAndReporter_CreatedAtBefore(target.getId(), ReportStatus.OPEN, oldEnough)
                    : reportRepository.countByComment_IdAndStatusAndReporter_CreatedAtBefore(target.getId(), ReportStatus.OPEN, oldEnough);
            if (open < AUTO_HIDE_REPORTS) {
                return null;
            }
            // Rapoartele rămân deschise: ținta rămâne în coadă până o vede un moderator.
            return apply(null, ModerationActionType.HIDE, target, "Reported by " + open + " students").getId();
        });
        if (hidden != null) {
            notificationService.contentModerated(hidden);
        }
    }

    /**
     * Hide (doar ce e publicat), remove (cu motiv, și ce e ascuns; nu se mai restaurează), restore (doar ce e ascuns)
     * sau dismiss („Păstrează” din coadă: doar ce e publicat și are rapoarte deschise), de către moderatorii facultății
     * comunității sau admin. Rapoartele deschise se închid, RESOLVED sau (la restore și dismiss) DISMISSED, iar
     * raportorii lor primesc REPORT_RESOLVED. Autorul e notificat, în afară de dismiss, care nu-i schimbă nimic.
     */
    public void moderate(TargetType type, UUID id, ModerationActionType action, String reason, String username) {
        String note = trimmed(reason);
        if (action == ModerationActionType.REMOVE && note == null) {
            throw new IllegalArgumentException("Removing needs a reason. The author will see it.");
        }
        Decision decision = transactionTemplate.execute(status -> {
            Account moderator = account(username);
            permissionService.requireActive(moderator);
            Moderatable target = lockTarget(type, id);
            if (!permissionService.canModerate(moderator, target.community())) {
                throw new ForbiddenException("Only the faculty's moderators and the admin can moderate here");
            }
            if (target.isDeleted()) {
                throw new IllegalArgumentException("The author already deleted this " + noun(target));
            }
            ContentStatus from = target.getStatus();
            boolean allowed = switch (action) {
                case HIDE, DISMISS -> from == ContentStatus.PUBLISHED;
                case REMOVE -> from != ContentStatus.REMOVED;
                case RESTORE -> from == ContentStatus.HIDDEN;
                default -> false; // acțiunile adminului pe conturi nu ajung aici (regex-ul din controller)
            };
            if (!allowed) {
                throw new IllegalArgumentException("Cannot " + lower(action) + " a " + noun(target) + " that is " + lower(from));
            }
            List<Report> open = target instanceof Post
                    ? reportRepository.findByPost_IdAndStatus(target.getId(), ReportStatus.OPEN)
                    : reportRepository.findByComment_IdAndStatus(target.getId(), ReportStatus.OPEN);
            if (action == ModerationActionType.DISMISS && open.isEmpty()) {
                throw new IllegalArgumentException("This " + noun(target) + " has no open reports to dismiss");
            }
            ReportStatus closed = action == ModerationActionType.HIDE || action == ModerationActionType.REMOVE
                    ? ReportStatus.RESOLVED : ReportStatus.DISMISSED;
            open.forEach(report -> report.close(closed));
            return new Decision(apply(moderator, action, target, note).getId(),
                    open.stream().map(report -> report.getReporter().getId()).toList());
        });
        if (action != ModerationActionType.DISMISS) {
            notificationService.contentModerated(decision.actionId());
        }
        notificationService.reportsReviewed(decision.actionId(), decision.reporterIds());
    }

    /** Ce a decis moderate, pentru notificările de după commit. */
    private record Decision(Long actionId, List<Long> reporterIds) {
    }

    /** Coada facultății (userflow §8.2): o intrare pe țintă, cea raportată mai demult prima. */
    @Transactional(readOnly = true)
    public List<QueueItem> queue(String facultyCode, String username) {
        Faculty faculty = moderatedFaculty(facultyCode, username);
        // shortcut: încarcă toate rapoartele deschise ale facultății; de paginat dacă o coadă ajunge la mii.
        return reportRepository.findOpenForFaculty(faculty.getId()).stream()
                .collect(Collectors.groupingBy(
                        report -> report.getPost() != null ? report.getPost().getId() : report.getComment().getId(),
                        LinkedHashMap::new, Collectors.toList()))
                .values().stream().map(QueueItem::of).toList();
    }

    /** O pagină din jurnalul facultății, cele mai noi primele; cursorul e id-ul ultimei intrări primite. */
    @Transactional(readOnly = true)
    public PageResponse<LogEntry> log(String facultyCode, Long cursor, String username) {
        Faculty faculty = moderatedFaculty(facultyCode, username);
        return page(moderationActionRepository.findLog(
                faculty.getId(), cursor == null ? Long.MAX_VALUE : cursor, PageRequest.of(0, LOG_PAGE_SIZE + 1)));
    }

    /**
     * /admin → Audit (userflow §9): tot jurnalul, și acțiunile adminului pe conturi, cu filtre opționale pe actor,
     * acțiune, facultate și interval de zile (inclusiv, ora României). Doar pentru admin.
     */
    @Transactional(readOnly = true)
    public PageResponse<LogEntry> audit(String actor, ModerationActionType action, String facultyCode,
                                        LocalDate from, LocalDate to, Long cursor, String username) {
        permissionService.requireAdmin(account(username));
        Short facultyId = facultyCode == null || facultyCode.isBlank() ? null
                : facultyRepository.findByCodeIgnoreCase(facultyCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Faculty not found: " + facultyCode)).getId();
        return page(moderationActionRepository.findAudit(
                actor == null || actor.isBlank() ? null : actor.strip().toLowerCase(Locale.ROOT),
                action,
                facultyId,
                from == null ? Instant.EPOCH : from.atStartOfDay(ROMANIA).toInstant(),
                to == null ? Account.PERMANENT : to.plusDays(1).atStartOfDay(ROMANIA).toInstant(),
                cursor == null ? Long.MAX_VALUE : cursor,
                PageRequest.of(0, LOG_PAGE_SIZE + 1)));
    }

    private static final ZoneId ROMANIA = ZoneId.of("Europe/Bucharest");

    /** Primește LOG_PAGE_SIZE + 1 rânduri: dacă a venit și ultimul, mai există o pagină după. */
    private static PageResponse<LogEntry> page(List<ModerationAction> found) {
        String nextCursor = null;
        if (found.size() > LOG_PAGE_SIZE) {
            found = found.subList(0, LOG_PAGE_SIZE);
            nextCursor = found.getLast().getId().toString();
        }
        return new PageResponse<>(found.stream().map(LogEntry::of).toList(), nextCursor);
    }

    private Faculty moderatedFaculty(String code, String username) {
        Faculty faculty = facultyRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty not found: " + code));
        if (!permissionService.canModerate(account(username), faculty)) {
            throw new ForbiddenException("Only the faculty's moderators and the admin can open its moderation queue");
        }
        return faculty;
    }

    /** Schimbă starea, ține la zi post_count și locurile fixate, și scrie decizia în jurnal. actor null = automat. */
    private ModerationAction apply(Account actor, ModerationActionType action, Moderatable target, String reason) {
        boolean counted = target.isPublished();
        target.setStatus(switch (action) {
            case HIDE -> ContentStatus.HIDDEN;
            case REMOVE -> ContentStatus.REMOVED;
            case RESTORE, DISMISS -> ContentStatus.PUBLISHED;
            default -> throw new IllegalArgumentException("Not a decision on content: " + action);
        });
        if (target instanceof Post post) {
            // O postare pe care n-o mai vede nimeni nu ține ocupat unul din cele 3 locuri fixate; restore n-o refixează.
            if (!post.isPublished()) {
                post.setPinnedAt(null);
            }
            if (counted != post.isPublished()) {
                subredditRepository.changePostCount(post.getSubreddit().getId(), counted ? -1 : 1);
            }
            // Ca la ștergerea autorului: n-o mai vede nimeni, deci poza și fișierele nu rămân în storage (pleacă după commit).
            if (action == ModerationActionType.REMOVE) {
                imageUploadService.delete(post.getImageUrl());
                attachmentService.deleteForPost(post.getId());
            }
        }
        ModerationAction logged = moderationActionRepository.save(new ModerationAction(actor, action, target, reason));
        LOGGER.info("{} {} {}: {}", noun(target), target.getId(), action, actor == null ? "automatic" : actor.getUsername());
        return logged;
    }

    private Moderatable lockTarget(TargetType type, UUID id) {
        return switch (type) {
            case POST -> postRepository.findByIdForUpdate(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Post not found: " + id));
            case COMMENT -> commentRepository.findByIdForUpdate(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + id));
        };
    }

    private Account account(String username) {
        return accountRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Authenticated account no longer exists"));
    }

    private static String noun(Moderatable target) {
        return target instanceof Post ? "post" : "comment";
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
