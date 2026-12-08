package com.upbunify.service;

import com.upbunify.exception.ForbiddenException;
import com.upbunify.model.Account;
import com.upbunify.model.Faculty;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.FacultyModeratorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/** The rules of architecture §6: who may post, comment and vote in a community, and who may delete there. */
@ExtendWith(MockitoExtension.class)
public class PermissionServiceTest {
    private static final Faculty ACS = new Faculty((short) 3, "ACS", "acs", "Automatică și Calculatoare");
    private static final Faculty ETTI = new Faculty((short) 4, "ETTI", "etti", "Electronică");

    @Mock
    private FacultyModeratorRepository facultyModeratorRepository;
    @InjectMocks
    private PermissionService permissionService;

    private static Account student(long id, Faculty faculty) {
        Account account = new Account();
        account.setId(id);
        account.setFaculty(faculty);
        return account;
    }

    private static Subreddit community(Faculty faculty) {
        Subreddit community = new Subreddit();
        community.setName("acs_an2");
        community.setFaculty(faculty);
        return community;
    }

    /**
     * Students of the community's faculty, of another faculty, and nobody logged in.
     * Expected result: only the first may participate; the others get ForbiddenException.
     */
    @Test
    public void testOnlyStudentsOfTheFacultyParticipate() {
        assertTrue(permissionService.canParticipate(student(1, ACS), community(ACS)));
        assertFalse(permissionService.canParticipate(student(2, ETTI), community(ACS)));
        assertFalse(permissionService.canParticipate(null, community(ACS)));
        assertThrows(ForbiddenException.class, () -> permissionService.requireParticipation(student(2, ETTI), community(ACS)));
    }

    /**
     * A community without a faculty (made by the admin or by an old account).
     * Expected result: every logged-in student may participate, but only the admin moderates it.
     */
    @Test
    public void testCommunityWithoutFacultyIsOpenAndOnlyTheAdminModeratesIt() {
        Account admin = student(9, null);
        admin.setRole("ADMIN");

        assertTrue(permissionService.canParticipate(student(2, ETTI), community(null)));
        assertFalse(permissionService.canModerate(student(2, ETTI), community(null)));
        assertTrue(permissionService.canModerate(admin, community(null)));
    }

    /**
     * An ETTI student appointed moderator of ACS, and the admin, who has no faculty.
     * Expected result: both may moderate and participate in an ACS community; a plain ACS student may not moderate.
     */
    @Test
    public void testModeratorsAndTheAdmin() {
        Account moderator = student(5, ETTI);
        when(facultyModeratorRepository.existsByFaculty_IdAndAccount_Id(ACS.getId(), 5L)).thenReturn(true);
        Account admin = student(9, null);
        admin.setRole("ADMIN");

        assertTrue(permissionService.canModerate(moderator, community(ACS)));
        assertTrue(permissionService.canParticipate(moderator, community(ACS)));
        assertTrue(permissionService.canModerate(admin, community(ACS)));
        assertTrue(permissionService.canParticipate(admin, community(ACS)));
        assertFalse(permissionService.canModerate(student(1, ACS), community(ACS)));
        assertThrows(ForbiddenException.class, () -> permissionService.requireAdmin(moderator));
    }
}
