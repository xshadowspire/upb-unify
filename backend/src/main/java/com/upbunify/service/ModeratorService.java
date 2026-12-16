package com.upbunify.service;

import com.upbunify.dto.ModeratorDto;
import com.upbunify.exception.ResourceNotFoundException;
import com.upbunify.model.Account;
import com.upbunify.model.Faculty;
import com.upbunify.model.FacultyModerator;
import com.upbunify.model.ModerationAction;
import com.upbunify.model.ModerationActionType;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.FacultyModeratorRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.ModerationActionRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Adminul numește și scoate moderatorii facultăților (pagina /admin, până la panoul din Faza 4). */
@Service
@RequiredArgsConstructor
public class ModeratorService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModeratorService.class);

    private final FacultyModeratorRepository facultyModeratorRepository;
    private final ModerationActionRepository moderationActionRepository;
    private final FacultyRepository facultyRepository;
    private final AccountRepository accountRepository;
    private final AuthenticationService authenticationService;
    private final PermissionService permissionService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<ModeratorDto> list() {
        requireAdmin();
        return facultyModeratorRepository.findAllWithFacultyAndAccount().stream().map(ModeratorDto::of).toList();
    }

    /** Numit de două ori rămâne o singură dată moderator. */
    @Transactional
    public void appoint(String facultyCode, String username) {
        Account admin = requireAdmin();
        Faculty faculty = findFaculty(facultyCode);
        Account account = accountRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("No account named " + username));
        if (!facultyModeratorRepository.existsByFaculty_IdAndAccount_Id(faculty.getId(), account.getId())) {
            facultyModeratorRepository.save(new FacultyModerator(faculty, account, admin));
            moderationActionRepository.save(
                    new ModerationAction(admin, ModerationActionType.APPOINT_MOD, account, faculty, null, null));
            notificationService.moderatorAppointed(faculty, account, admin);
            LOGGER.info("{} is now a moderator of {}", account.getUsername(), faculty.getCode());
        }
    }

    @Transactional
    public void remove(String facultyCode, String username) {
        Account admin = requireAdmin();
        Faculty faculty = findFaculty(facultyCode);
        accountRepository.findByUsernameIgnoreCase(username).ifPresent(account -> {
            if (facultyModeratorRepository.deleteByFacultyIdAndAccountId(faculty.getId(), account.getId()) > 0) {
                moderationActionRepository.save(
                        new ModerationAction(admin, ModerationActionType.REVOKE_MOD, account, faculty, null, null));
                LOGGER.info("{} is no longer a moderator of {}", account.getUsername(), faculty.getCode());
            }
        });
    }

    private Account requireAdmin() {
        Account account = accountRepository.findByUsername(authenticationService.requireAuthenticatedUsername())
                .orElse(null);
        permissionService.requireAdmin(account);
        return account;
    }

    private Faculty findFaculty(String code) {
        return facultyRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new ResourceNotFoundException("No faculty with code " + code));
    }
}
