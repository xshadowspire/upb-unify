package com.upbunify.service;

import com.upbunify.exception.ForbiddenException;
import com.upbunify.model.Account;
import com.upbunify.model.ContentStatus;
import com.upbunify.model.Faculty;
import com.upbunify.model.Moderatable;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.FacultyModeratorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Cine ce poate face (architecture §6), într-un singur loc. Citește oricine, chiar și nelogat.
 * Postezi, comentezi și votezi doar în comunitățile facultății tale. Moderatorii facultății și adminul pot șterge
 * conținutul oricui de acolo. O comunitate fără facultate e deschisă tuturor și o moderează doar adminul.
 * Serviciile verifică aici, nu în controllere, ca nicio rută să nu ocolească regula.
 */
@Service
@RequiredArgsConstructor
public class PermissionService {

    private final FacultyModeratorRepository facultyModeratorRepository;

    public boolean isAdmin(Account account) {
        return account != null && "ADMIN".equals(account.getRole());
    }

    public boolean canModerate(Account account, Subreddit community) {
        return canModerate(account, community.getFaculty());
    }

    /** Moderatorii facultății și adminul; o comunitate fără facultate (null) o moderează doar adminul. */
    public boolean canModerate(Account account, Faculty faculty) {
        if (isAdmin(account)) {
            return true;
        }
        return account != null && faculty != null
                && facultyModeratorRepository.existsByFaculty_IdAndAccount_Id(faculty.getId(), account.getId());
    }

    /**
     * Conținutul ascuns (HIDDEN) îl mai văd doar autorul și moderatorii facultății, cu un banner; cel scos (REMOVED)
     * nu-l mai vede nimeni (userflow §11.2). Ceilalți văd [removed].
     */
    public boolean canSee(Account viewer, Moderatable content) {
        return content.isPublished()
                || (content.getStatus() == ContentStatus.HIDDEN && viewer != null
                    && (content.isAuthoredBy(viewer) || canModerate(viewer, content.community())));
    }

    public boolean canParticipate(Account account, Subreddit community) {
        if (account == null) {
            return false;
        }
        Faculty faculty = community.getFaculty();
        return faculty == null
                || (account.getFaculty() != null && faculty.getId().equals(account.getFaculty().getId()))
                || canModerate(account, community);
    }

    /** Un cont suspendat doar citește (userflow §9): nu postează, comentează, votează, raportează și nu moderează. */
    public void requireActive(Account account) {
        if (account != null && account.isSuspended()) {
            throw new ForbiddenException(Account.PERMANENT.equals(account.getSuspendedUntil())
                    ? "Your account is suspended. You can still read."
                    : "Your account is suspended until " + UNTIL.format(account.getSuspendedUntil()) + ". You can still read.");
        }
    }

    private static final DateTimeFormatter UNTIL =
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH).withZone(ZoneId.of("Europe/Bucharest"));

    public void requireParticipation(Account account, Subreddit community) {
        requireActive(account);
        if (!canParticipate(account, community)) {
            throw new ForbiddenException("Only " + community.getFaculty().getCode()
                    + " students can post, comment and vote in " + community.getName() + ". Everyone can read it.");
        }
    }

    public void requireAdmin(Account account) {
        if (!isAdmin(account)) {
            throw new ForbiddenException("Only the admin can do this");
        }
    }
}
