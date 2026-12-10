package com.upbunify.service;

import com.upbunify.dto.AccountDto;
import com.upbunify.model.Account;
import com.upbunify.model.Faculty;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.RefreshTokenRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.argThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Contains a set of unit tests for each method in AccountService.
 */
@ExtendWith(MockitoExtension.class)
public class AccountServiceTest {
    @InjectMocks
    private AccountService accountService;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private StorageService storageService;
    @Mock
    private PostRepository postRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private SubredditRepository subredditRepository;
    @Mock
    private FacultyService facultyService;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private com.upbunify.repository.FacultyModeratorRepository facultyModeratorRepository;
    @Mock
    private com.upbunify.repository.CommunityFollowRepository communityFollowRepository;
    @Mock
    private com.upbunify.repository.NotificationRepository notificationRepository;
    @Mock
    private AttachmentService attachmentService;
    // Filtrul real: testele verifică ce nume trec.
    @Spy
    private FastContentFilterService contentFilterService = new FastContentFilterService();

    @BeforeEach
    public void setUp() {
        contentFilterService.init();
    }

    /**
     * Register with a blocked word as the username, alone and joined to other text with "_".
     * Expected result: both are refused before anything is saved.
     */
    @Test
    public void testRegisterAccountWithBlockedUsername() {
        when(facultyService.requireFacultyFor(any())).thenReturn(new Faculty((short) 3, "ACS", "acs", "Automatică și Calculatoare"));
        for (String username : List.of("fuck", "fuck_ana")) {
            AccountDto.RegistrationRequest request = new AccountDto.RegistrationRequest();
            request.setUsername(username);
            request.setPassword("test_password");
            request.setEmail("ana@stud.acs.upb.ro");
            assertThrows(IllegalArgumentException.class, () -> accountService.registerAccount(request));
        }
        verify(accountRepository, never()).save(any());
    }

    /**
     * Register a valid account.
     * Expected result: returns mockAccount, passwordEncoder.encode() and accountRepository.save() invoked with no errors.
     */
    @Test
    public void testRegisterAccount() {
        AccountDto.RegistrationRequest mockRequest = new AccountDto.RegistrationRequest();
        mockRequest.setUsername("test_user");
        mockRequest.setPassword("test_password");
        mockRequest.setEmail("Test@Stud.ACS.upb.ro");

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("hashed_password");
        mockAccount.setEmail("test@stud.acs.upb.ro");

        Faculty acs = new Faculty((short) 3, "ACS", "acs", "Automatică și Calculatoare");
        when(facultyService.requireFacultyFor("test@stud.acs.upb.ro")).thenReturn(acs);
        when(passwordEncoder.encode("test_password")).thenReturn("hashed_password");
        when(accountRepository.save(any(Account.class))).thenReturn(mockAccount);

        Account createdAccount = accountService.registerAccount(mockRequest);
        assertNotNull(createdAccount);
        assertEquals(mockAccount, createdAccount);

        verify(passwordEncoder).encode("test_password");
        // Emailul se salvează cu litere mici, ca Test@... și test@... să nu devină două conturi,
        // iar facultatea vine din domeniul lui.
        verify(accountRepository).save(argThat(account ->
                account.getEmail().equals("test@stud.acs.upb.ro") && account.getFaculty() == acs));
    }

    /**
     * Get current user profile.
     * Expected result: returns the UserProfile with fields corresponding to mockAccount with no errors.
     */
    @Test
    public void testGetCurrentUserProfile() {
        Account mockAccount = new Account();
        mockAccount.setId((long)1);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");
        mockAccount.setCreatedAt(LocalDateTime.now());
        mockAccount.setDisplayName("Test User");
        mockAccount.setAvatarUrl("avatarurl.com");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));

        AccountDto.UserProfile userProfile = accountService.getCurrentUserProfile("test_user");
        assertEquals("test_user", userProfile.getUsername());
        assertEquals("Test User", userProfile.getDisplayName());
        assertEquals("test@email.com", userProfile.getEmail());
        assertEquals("avatarurl.com", userProfile.getAvatarUrl());
    }

    /**
     * Update an existing user account.
     * Expected result: mockAccount updated with no errors.
     */
    @Test
    public void testUpdateUserProfile() {
        AccountDto.UpdateUserProfileRequest mockRequest = new AccountDto.UpdateUserProfileRequest();
        mockRequest.setDisplayName("New Test User");
        mockRequest.setAvatarUrl("newavatarurl.com");

        Account mockAccount = new Account();
        mockAccount.setId((long)1);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");
        mockAccount.setCreatedAt(LocalDateTime.now());
        mockAccount.setDisplayName("Test User");
        mockAccount.setAvatarUrl("avatarurl.com");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(accountRepository.save(any(Account.class))).thenReturn(mockAccount);
        when(storageService.isPublicUrl("newavatarurl.com")).thenReturn(true);

        AccountDto.UserProfile userProfile = accountService.updateUserProfile("test_user", mockRequest);
        assertEquals("New Test User", userProfile.getDisplayName());
        assertEquals("newavatarurl.com", userProfile.getAvatarUrl());
    }

    /**
     * Change the password for an existing account.
     * Expected result: password changed for mockAccount with no errors.
     */
    @Test
    public void testChangePassword() {
        AccountDto.UpdatePasswordRequest mockRequest = new AccountDto.UpdatePasswordRequest();
        mockRequest.setCurrentPassword("test_password");
        mockRequest.setNewPassword("new_test_password");

        Account mockAccount = new Account();
        mockAccount.setId((long)1);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");
        mockAccount.setCreatedAt(LocalDateTime.now());

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(accountRepository.save(any(Account.class))).thenReturn(mockAccount);
        when(passwordEncoder.encode("new_test_password")).thenReturn("new_hashed_password");
        when(passwordEncoder.matches(mockRequest.getCurrentPassword(), mockAccount.getPassword())).thenReturn(true);

        accountService.changePassword("test_user", mockRequest);
        assertEquals("new_hashed_password", mockAccount.getPassword());
        verify(passwordEncoder).encode("new_test_password");
        verify(accountRepository).save(any(Account.class));
        verify(refreshTokenRepository).deleteAllForAccount(1L);
    }

    /**
     * Delete an existing account.
     * Expected result: mockAccount deleted with no errors.
     */
    @Test
    public void testDeleteAccount() {
        Account mockAccount = new Account();
        mockAccount.setId(1L);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");
        mockAccount.setCreatedAt(LocalDateTime.now());

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        doAnswer(invocation -> {
                mockAccount.setDeleted(true);
                return null;
                }).when(accountRepository).deleteByUsername("test_user");
        when(passwordEncoder.matches("test_password", mockAccount.getPassword())).thenReturn(true);
        when(postRepository.findImageUrlsByAuthorId(1L)).thenReturn(List.of("https://cdn.example/images/a.jpg"));

        accountService.deleteAccount("test_user", "test_password");

        assertTrue(mockAccount.isDeleted());
        verify(postRepository).softDeleteByAuthorId(eq(1L), any());
        verify(commentRepository).softDeleteByAuthorId(eq(1L), any());
        verify(subredditRepository).recountPostCountsForAuthor(1L);
        verify(subredditRepository).deleteEmptyByCreatorId(1L);
        verify(refreshTokenRepository).deleteAllForAccount(1L);
        verify(notificationRepository).deleteAllForRecipient(1L);
        verify(storageService).deleteByUrl("https://cdn.example/images/a.jpg");
    }

    /**
     * Avatar link to another server.
     * Expected result: rejected, so the other server cannot log who views the profile.
     */
    @Test
    public void testUpdateUserProfileRejectsExternalAvatar() {
        AccountDto.UpdateUserProfileRequest mockRequest = new AccountDto.UpdateUserProfileRequest();
        mockRequest.setAvatarUrl("https://tracker.example/pixel.png");

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(storageService.isPublicUrl("https://tracker.example/pixel.png")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> accountService.updateUserProfile("test_user", mockRequest));
        verify(accountRepository, never()).save(any(Account.class));
    }
}
