package com.upbunify.service;

import com.upbunify.dto.AdminDto;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.model.Account;
import com.upbunify.model.ModerationAction;
import com.upbunify.model.ModerationActionType;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.FacultyModeratorRepository;
import com.upbunify.repository.ModerationActionRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * /admin → Utilizatori (userflow §9): căutarea conturilor, suspendarea și ridicarea ei. Doar pentru admin. Un cont
 * suspendat se loghează și citește, dar nu mai participă (PermissionService.requireActive); sesiunile lui rămân.
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminService.class);
    static final int USERS_LIMIT = 20;
    private static final Set<Integer> SUSPENSION_DAYS = Set.of(1, 7, 30);

    private final AccountRepository accountRepository;
    private final FacultyModeratorRepository facultyModeratorRepository;
    private final ModerationActionRepository moderationActionRepository;
    private final AuthenticationService authenticationService;
    private final PermissionService permissionService;
    private final NotificationService notificationService;

    /** După nume sau email; fără text, conturile cele mai noi. */
    // shortcut: primele 20 de potriviri, fără paginare; adminul îngustează căutarea. De paginat dacă ajută cuiva.
    @Transactional(readOnly = true)
    public List<AdminDto.User> users(String query) {
        requireAdmin();
        Map<Long, List<String>> moderatorOf = facultyModeratorRepository.findAllWithFacultyAndAccount().stream()
                .collect(Collectors.groupingBy(moderator -> moderator.getAccount().getId(),
                        Collectors.mapping(moderator -> moderator.getFaculty().getCode(), Collectors.toList())));
        // „_” e des în nume (maria_d), deci se caută literal, ca și „%”.
        String text = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        String pattern = "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return accountRepository.search(pattern, PageRequest.of(0, USERS_LIMIT)).stream()
                .map(account -> AdminDto.User.of(account, moderatorOf.getOrDefault(account.getId(), List.of())))
                .toList();
    }

    /** 1, 7 sau 30 de zile, sau permanent (days null). O suspendare nouă o înlocuiește pe cea de dinainte. */
    @Transactional
    public AdminDto.User suspend(String username, AdminDto.SuspendRequest request) {
        Account admin = requireAdmin();
        if (request.days() != null && !SUSPENSION_DAYS.contains(request.days())) {
            throw new IllegalArgumentException("A suspension lasts 1, 7 or 30 days, or is permanent");
        }
        Account account = findAccount(username);
        if (permissionService.isAdmin(account)) {
            throw new IllegalArgumentException("The admin account cannot be suspended");
        }
        Instant until = request.days() == null ? Account.PERMANENT : Instant.now().plus(Duration.ofDays(request.days()));
        account.setSuspendedUntil(until);
        ModerationAction action = moderationActionRepository.save(new ModerationAction(
                admin, ModerationActionType.SUSPEND, account, account.getFaculty(), request.reason().strip(), until));
        notificationService.accountSuspended(action);
        LOGGER.info("{} suspended until {} by {}", account.getUsername(), until, admin.getUsername());
        return user(account);
    }

    /** Ridicată de două ori, sau după ce a expirat, nu mai scrie nimic în jurnal. */
    @Transactional
    public AdminDto.User unsuspend(String username) {
        Account admin = requireAdmin();
        Account account = findAccount(username);
        if (account.isSuspended()) {
            account.setSuspendedUntil(null);
            moderationActionRepository.save(new ModerationAction(
                    admin, ModerationActionType.UNSUSPEND, account, account.getFaculty(), null, null));
            LOGGER.info("{} unsuspended by {}", account.getUsername(), admin.getUsername());
        }
        return user(account);
    }

    private AdminDto.User user(Account account) {
        return AdminDto.User.of(account, facultyModeratorRepository.findFacultyCodesByAccountId(account.getId()));
    }

    private Account findAccount(String username) {
        return accountRepository.findByUsernameIgnoreCase(username).filter(account -> !account.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("No account named " + username));
    }

    private Account requireAdmin() {
        Account account = accountRepository.findByUsername(authenticationService.requireAuthenticatedUsername())
                .orElse(null);
        permissionService.requireAdmin(account);
        return account;
    }
}
