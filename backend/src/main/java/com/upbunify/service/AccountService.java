package com.upbunify.service;

import com.upbunify.dto.AccountDto;
import com.upbunify.dto.FacultyDto;
import com.upbunify.exception.ForbiddenException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Account;
import com.upbunify.model.Faculty;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.CommunityFollowRepository;
import com.upbunify.repository.FacultyModeratorRepository;
import com.upbunify.repository.NotificationRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.RefreshTokenRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.storage.StorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Câmpurile cererilor sunt validate deja în controller (@Valid pe DTO-urile din {@link AccountDto}),
 * deci aici rămân doar regulile care au nevoie de baza de date.
 */
@Service
public class AccountService {

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private StorageService storageService;

    @Autowired
    private AttachmentService attachmentService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private SubredditRepository subredditRepository;

    @Autowired
    private FacultyService facultyService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private FacultyModeratorRepository facultyModeratorRepository;

    @Autowired
    private CommunityFollowRepository communityFollowRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private FastContentFilterService contentFilterService;

    private static final Logger LOGGER = LoggerFactory.getLogger(AccountService.class);

    public Account registerAccount(AccountDto.RegistrationRequest request) {
        LOGGER.info("Attempting to register account with username: {}", request.getUsername());
        // Un student = un cont: Ana@... și ana@... sunt aceeași căsuță, Ana_Pop și ana_pop același nume.
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        Faculty faculty = facultyService.requireFacultyFor(email);
        // Numele apare lângă fiecare postare și nu se mai poate schimba; ca la comunități, îl refuzăm.
        if (!request.getUsername().equals(contentFilterService.sanitize(request.getUsername()))) {
            throw new IllegalArgumentException("Username contains a blocked word");
        }
        if (accountRepository.existsByUsernameIgnoreCase(request.getUsername())) {
            LOGGER.warn("Registration failed: username already exists: {}", request.getUsername());
            throw new IllegalArgumentException("Username already exists");
        }
        if (accountRepository.existsByEmail(email)) {
            LOGGER.warn("Registration failed: email already exists: {}", email);
            throw new IllegalArgumentException("Email already exists");
        }

        Account newAccount = new Account();
        newAccount.setUsername(request.getUsername());
        newAccount.setEmail(email);
        newAccount.setPassword(passwordEncoder.encode(request.getPassword()));
        newAccount.setFaculty(faculty);

        Account saved = accountRepository.save(newAccount);
        LOGGER.info("Account registered successfully for username: {}", request.getUsername());
        return saved;
    }

    public AccountDto.UserProfile getCurrentUserProfile(String username) {
        AccountDto.UserProfile userProfile = toProfile(findAccount(username));
        LOGGER.info("User profile retrieved successfully for username: {}", username);
        return userProfile;
    }

    @Transactional
    public AccountDto.UserProfile updateUserProfile(String username, AccountDto.UpdateUserProfileRequest request) {
        Account account = findAccount(username);

        if (request.getDisplayName() != null) {
            account.setDisplayName(request.getDisplayName());
        }
        if (request.getAvatarUrl() != null) {
            // Un link spre alt server ar afla IP-ul și ora fiecărui vizitator; primim doar imagini din storage-ul nostru.
            if (!request.getAvatarUrl().isBlank() && !storageService.isPublicUrl(request.getAvatarUrl())) {
                throw new IllegalArgumentException("Avatar must be an image uploaded to UPB Unify");
            }
            account.setAvatarUrl(request.getAvatarUrl());
        }

        accountRepository.save(account);
        LOGGER.info("User profile updated successfully for username: {}", username);
        return toProfile(account);
    }

    /** @return contul cu parola nouă, ca să i se dea un token nou: tokenurile vechi nu mai trec. */
    @Transactional
    public Account changePassword(String username, AccountDto.UpdatePasswordRequest request) {
        Account account = findAccount(username);

        if (!passwordEncoder.matches(request.getCurrentPassword(), account.getPassword())) {
            LOGGER.warn("Change password failed: incorrect current password for username: {}", username);
            throw new IllegalArgumentException("Current password is incorrect");
        }

        account.setPassword(passwordEncoder.encode(request.getNewPassword()));
        accountRepository.save(account);
        // Cine a aflat parola veche nu mai rămâne logat pe alt dispozitiv.
        refreshTokenRepository.deleteAllForAccount(account.getId());
        LOGGER.info("Password changed successfully for username: {}", username);
        return account;
    }

    @Transactional
    public void deleteAccount(String username, String password) {
        Account account = findAccount(username);
        // Ștergerea eliberează emailul, deci un cont nou cu același email ar scăpa de suspendare.
        if (account.isSuspended()) {
            throw new ForbiddenException("A suspended account can be deleted only after the suspension ends");
        }

        if (!passwordEncoder.matches(password, account.getPassword())) {
            LOGGER.warn("Delete account failed: invalid password for username: {}", username);
            throw new IllegalArgumentException("Invalid password");
        }

        // Ca pe Reddit: postările și comentariile lui apar ca [deleted], răspunsurile celorlalți rămân.
        Instant now = Instant.now();
        List<String> images = postRepository.findImageUrlsByAuthorId(account.getId());
        postRepository.softDeleteByAuthorId(account.getId(), now);
        commentRepository.softDeleteByAuthorId(account.getId(), now);
        subredditRepository.recountPostCountsForAuthor(account.getId());
        // După ștergere nimeni nu le mai poate administra; cele cu postări așteaptă panoul de admin.
        subredditRepository.deleteEmptyByCreatorId(account.getId());
        refreshTokenRepository.deleteAllForAccount(account.getId());
        // Contul rămâne în tabel ca [deleted], dar nu mai moderează nimic.
        facultyModeratorRepository.deleteAllForAccount(account.getId());
        communityFollowRepository.deleteAllForAccount(account.getId());
        notificationRepository.deleteAllForRecipient(account.getId());
        // Fișierele materialelor lui (și cele urcate, dar nepublicate): postările lor sunt acum [deleted].
        attachmentService.deleteForOwner(account.getId());
        accountRepository.deleteByUsername(username);
        images.forEach(storageService::deleteByUrl);
        LOGGER.info("Account deleted successfully for username: {}", username);
    }

    private Account findAccount(String username) {
        return accountRepository.findByUsername(username)
                .orElseThrow(() -> {
                    LOGGER.warn("Account not found for username: {}", username);
                    return new IllegalArgumentException("Account not found");
                });
    }

    // Rolul și facultățile moderate spun frontend-ului ce butoane să arate; serverul verifică oricum (PermissionService).
    private AccountDto.UserProfile toProfile(Account account) {
        AccountDto.UserProfile userProfile = new AccountDto.UserProfile();
        userProfile.setUsername(account.getUsername());
        userProfile.setEmail(account.getEmail());
        userProfile.setDisplayName(account.getDisplayName());
        userProfile.setAvatarUrl(account.getAvatarUrl());
        userProfile.setFaculty(FacultyDto.of(account.getFaculty()));
        userProfile.setRole(account.getRole());
        userProfile.setModeratorOf(facultyModeratorRepository.findFacultyCodesByAccountId(account.getId()));
        userProfile.setSuspendedUntil(account.isSuspended() ? account.getSuspendedUntil() : null);
        return userProfile;
    }
}
