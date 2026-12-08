package com.upbunify.service;

import com.upbunify.dto.SubredditDto;
import com.upbunify.model.Account;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.storage.StorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Contains a set of unit tests for each method in SubredditService.
 */
@ExtendWith(MockitoExtension.class)
public class SubredditServiceTest {
    @Mock
    private StorageService storageService;
    @InjectMocks
    private SubredditService subredditService;
    @Mock
    private SubredditRepository subredditRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private PermissionService permissionService;
    @Mock
    private PostRepository postRepository;
    // Serviciul real: citește utilizatorul din SecurityContextHolder, pe care testele îl setează.
    @Spy
    private AuthenticationService authenticationService = new AuthenticationService(null);
    @Mock
    private SecurityContext securityContext;
    @Mock
    private Authentication authentication;
    // Filtrul real, ca testele să vadă textul care ajunge în baza de date.
    @Spy
    private FastContentFilterService contentFilterService = new FastContentFilterService();

    @BeforeEach
    public void setUp() {
        contentFilterService.init();
    }

    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Create a community named after a blocked word, then one with a blocked word in its description.
     * Expected result: the name is refused; the description is saved with the word starred out.
     */
    @Test
    public void testCreateSubreddit_blockedWords() {
        SecurityContextHolder.setContext(securityContext);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        assertThrows(IllegalArgumentException.class, () -> subredditService.createSubreddit(
                new SubredditDto.CreateSubredditRequest("fuck", "Test Sub", "Sub for testing", null, null)));

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(new Account()));
        when(subredditRepository.save(any(Subreddit.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Subreddit created = subredditService.createSubreddit(
                new SubredditDto.CreateSubredditRequest("test_sub", "Test Sub", "fuck exams", null, null));
        assertEquals("**** exams", created.getDescription());
    }

    /**
     * Create a valid subreddit.
     * Expected result: returns mockSubreddit with no errors.
     */
    @Test
    public void testCreateSubreddit() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");
        mockSubreddit.setCreator(mockAccount);

        SubredditDto.CreateSubredditRequest mockRequest = new SubredditDto.CreateSubredditRequest(
                "test_sub",
                "Test Sub",
                "Sub for testing",
                "iconurl.com",
                null
        );

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(subredditRepository.existsByNameIgnoreCase("test_sub")).thenReturn(false);
        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(subredditRepository.save(any(Subreddit.class))).thenReturn(mockSubreddit);

        when(storageService.isPublicUrl("iconurl.com")).thenReturn(true);
        Subreddit createdSubreddit = subredditService.createSubreddit(mockRequest);
        assertEquals(mockSubreddit, createdSubreddit);
    }

    /**
     * Get subreddits by the creator's username.
     * Expected result: returns a list that contains mockSubreddit with no errors.
     */
    @Test
    public void testGetSubredditsByCreatorUsername() {
        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");
        mockSubreddit.setCreator(mockAccount);

        List<Subreddit> mockList = new ArrayList<>();
        mockList.add(mockSubreddit);

        when(subredditRepository.findByCreator_Username("test_user")).thenReturn(mockList);

        List<Subreddit> retrievedList = subredditService.getSubredditsByCreatorUsername("test_user");
        assertEquals(mockList, retrievedList);
    }

    /**
     * Get an existing subreddit by name
     * Expected result: returns mockSubreddit with no errors.
     */
    @Test
    public void testGetSubredditByName() {
        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");

        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(mockSubreddit));

        Subreddit retrievedSubreddit = subredditService.getSubredditByName("test_sub");
        assertEquals(mockSubreddit, retrievedSubreddit);
    }

    /**
     * Edit an existing subreddit.
     * Expected result: mockSubreddit updated with no errors.
     */
    @Test
    public void testEditSubreddit() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setId(1L);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");
        mockSubreddit.setCreator(mockAccount);

        SubredditDto.EditSubredditRequest mockRequest = new SubredditDto.EditSubredditRequest(
                "New Display Name",
                "This is a new description",
                "newiconurl.com"
        );

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(mockSubreddit));
        when(subredditRepository.save(any(Subreddit.class))).thenReturn(mockSubreddit);

        when(storageService.isPublicUrl("newiconurl.com")).thenReturn(true);
        Subreddit editedSubreddit = subredditService.editSubreddit("test_sub", mockRequest);
        assertEquals(mockSubreddit, editedSubreddit);
    }

    /**
     * Delete an existing subreddit.
     * Expected result: mockSubreddit deleted with no errors.
     */
    @Test
    public void testDeleteSubreddit() {
        SecurityContextHolder.setContext(securityContext);

        Account mockAccount = new Account();
        mockAccount.setId(1L);
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("test_password");
        mockAccount.setEmail("test@email.com");

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("Test Sub");
        mockSubreddit.setDescription("Sub for testing");
        mockSubreddit.setCreator(mockAccount);

        AtomicReference<Subreddit> mockSubredditReference = new AtomicReference<>(mockSubreddit);

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(mockSubreddit));

        doAnswer(invocation -> {
            mockSubredditReference.set(null);
            return null;
        }).when(subredditRepository).deleteByName("test_sub");

        subredditService.deleteSubreddit("test_sub");

        assertTrue(mockSubredditReference.get() == null);
    }

    // Postările șterse trimit tot spre comunitate, deci o comunitate cu postări nu se șterge.
    @Test
    public void testDeleteSubredditWithPostsIsRefused() {
        SecurityContextHolder.setContext(securityContext);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");

        Account mockAccount = new Account();
        mockAccount.setId(1L);
        mockAccount.setUsername("test_user");
        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setCreator(mockAccount);

        when(accountRepository.findByUsername("test_user")).thenReturn(Optional.of(mockAccount));
        when(subredditRepository.findByName("test_sub")).thenReturn(Optional.of(mockSubreddit));
        when(postRepository.existsBySubreddit_Id(any())).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> subredditService.deleteSubreddit("test_sub"));
        verify(subredditRepository, never()).deleteByName(any());
    }

    /**
     * Get all subreddits.
     * Expected result: returns a list that contains mockSubreddit with no errors.
     */
    @Test
    public void testGetAllSubreddits() {
        Subreddit mockSubreddit = new Subreddit();
        List<Subreddit> mockSubredditList = new ArrayList<>();
        mockSubredditList.add(mockSubreddit);

        when(subredditRepository.findAll()).thenReturn(mockSubredditList);

        List<Subreddit> retrievedList = subredditService.getAllSubreddits();

        assertEquals(mockSubredditList, retrievedList);
    }
}