package com.upbunify.controller;

import com.upbunify.dto.SubredditDto;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.SubredditRepository;
import tools.jackson.databind.ObjectMapper;
import com.upbunify.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contains a set of integration tests for each method in SubredditController.
 */
@AutoConfigureMockMvc
public class SubredditControllerIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private SubredditRepository subredditRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private StorageService storageService;
    @Autowired
    private FacultyRepository facultyRepository;

    /**
     * Create a valid subreddit.
     * Expected result: subreddit persists with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testCreateNewSubreddit() throws Exception {
        SubredditDto.CreateSubredditRequest request = new SubredditDto.CreateSubredditRequest(
                "test_sub",
                "test sub",
                "for testing",
                null,
                null
        );

        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("test_password"));
        account.setEmail("test@email.com");

        accountRepository.save(account);
        UserDetails details = new CustomUserDetails(account);

        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/communities")
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("test_sub"))
                .andExpect(jsonPath("$.creator").value("test_user"));

        assertTrue(subredditRepository.existsByName("test_sub"));
    }

    // Numele apare în link, deci „Test_Sub” ar fi aceeași comunitate cu „test_sub”.
    @Test
    @Transactional
    public void testCreateSubredditWithSameNameInOtherCaseIsRejected() throws Exception {
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("test_password"));
        account.setEmail("test@email.com");
        accountRepository.save(account);

        Subreddit subreddit = new Subreddit();
        subreddit.setName("test_sub");
        subreddit.setDisplayName("test sub");
        subreddit.setDescription("for testing");
        subreddit.setCreator(account);
        subredditRepository.save(subreddit);

        SubredditDto.CreateSubredditRequest request = new SubredditDto.CreateSubredditRequest(
                "Test_Sub", "other sub", "for testing", null, null);

        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/communities")
                        .with(user(new CustomUserDetails(account)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        assertFalse(subredditRepository.existsByName("Test_Sub"));
    }

    /**
     * Edit an existing subreddit.
     * Expected result: subreddit edited with no errors
     * @throws Exception
     */
    @Test
    @Transactional
    public void testEditSubreddit() throws Exception {
        SubredditDto.EditSubredditRequest request = new SubredditDto.EditSubredditRequest(
                "new name",
                "new description",
                storageService.publicUrl("images/icon.jpg")
        );

        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("test_password"));
        account.setEmail("test@email.com");
        accountRepository.save(account);
        UserDetails details = new CustomUserDetails(account);

        Subreddit subreddit = new Subreddit();
        subreddit.setName("test_sub");
        subreddit.setDisplayName("test sub");
        subreddit.setDescription("for testing");
        subreddit.setCreator(account);
        subredditRepository.save(subreddit);

        mockMvc.perform(MockMvcRequestBuilders.put("/api/v1/communities/{name}", "test_sub")
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("new name"))
                .andExpect(jsonPath("$.description").value("new description"))
                .andExpect(jsonPath("$.iconUrl").value(storageService.publicUrl("images/icon.jpg")));

        Subreddit editedSubreddit = subredditRepository.findByName("test_sub")
                .orElseThrow(() -> new Exception());

        assertEquals("new name", editedSubreddit.getDisplayName());
    }

    /**
     * Delete an existing subreddit with no posts.
     * Expected result: subreddit deleted with no errors.
     * @throws Exception
     */
    // Fără @Transactional: testul trebuie să ruleze ca în producție, unde serviciul își deschide singur
    // tranzacția. Cu tranzacția testului, lipsa ei din serviciu trecea neobservată. Numele sunt unice
    // pentru că datele rămân în baza de test.
    @Test
    public void testDeleteSubreddit() throws Exception{
        Account account = new Account();
        account.setUsername("delete_sub_user");
        account.setPassword(passwordEncoder.encode("test_password"));
        account.setEmail("delete_sub@email.com");
        accountRepository.save(account);
        UserDetails details = new CustomUserDetails(account);

        Subreddit subreddit = new Subreddit();
        subreddit.setName("delete_sub");
        subreddit.setDisplayName("delete sub");
        subreddit.setDescription("for testing");
        subreddit.setCreator(account);
        subredditRepository.save(subreddit);

        mockMvc.perform(MockMvcRequestBuilders.delete("/api/v1/communities/{name}", "delete_sub")
                        .with(user(details)))
                .andExpect(status().isNoContent());

        assertFalse(subredditRepository.existsByName("delete_sub"));
    }

    /**
     * Get all subreddits.
     * Expected result: returns a list of SubredditResponse objects for all subreddits with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testGetAllSubreddits() throws Exception {
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("test_password"));
        account.setEmail("test@email.com");
        accountRepository.save(account);

        Subreddit subreddit = new Subreddit();
        subreddit.setName("test_sub");
        subreddit.setDisplayName("test sub");
        subreddit.setDescription("for testing");
        subreddit.setCreator(account);
        subredditRepository.save(subreddit);

        // Lista are și cele 15 comunități principale din V11, tot cu 0 postări.
        mockMvc.perform(get("/api/v1/communities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'test_sub')].kind").value("GENERAL"))
                .andExpect(jsonPath("$[?(@.name == 'acs')].kind").value("FACULTY"));
    }

    /**
     * Get subreddits by the creator's username.
     * Expected result: returns a list of SubredditResponse objects with the corresponding creator username.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testGetByCreator() throws Exception {
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("test_password"));
        account.setEmail("test@email.com");
        accountRepository.save(account);

        Subreddit subreddit = new Subreddit();
        subreddit.setName("test_sub");
        subreddit.setDisplayName("test sub");
        subreddit.setDescription("for testing");
        subreddit.setCreator(account);
        subredditRepository.save(subreddit);

        mockMvc.perform(get("/api/v1/communities/by-creator/{username}", "test_user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("test_sub"));
    }

    /**
     * Get subreddit by name.
     * Expected result: returns the SubredditResponse with the corresponding name.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testGetSubredditByName() throws Exception{
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("test_password"));
        account.setEmail("test@email.com");
        accountRepository.save(account);

        Subreddit subreddit = new Subreddit();
        subreddit.setName("test_sub");
        subreddit.setDisplayName("test sub");
        subreddit.setDescription("for testing");
        subreddit.setCreator(account);
        subredditRepository.save(subreddit);

        mockMvc.perform(get("/api/v1/communities/{name}", "test_sub"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("test_sub"))
                .andExpect(jsonPath("$.creator").value("test_user"));
    }

    // Fără @Transactional, ca în producție: maparea citește facultatea și părintele după ce tranzacția s-a închis.
    // Cu tranzacția testului, o asociere lăsată lazy trecea aici și dădea 500 pe server.
    @Test
    public void testCommunitiesAreMappedOutsideTheTransaction() throws Exception {
        mockMvc.perform(get("/api/v1/communities"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/communities/{name}", "acs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.faculty").value("ACS"))
                .andExpect(jsonPath("$.kind").value("FACULTY"));
    }

    private Account student(String username, String facultyCode) {
        Account account = new Account(username, username + "@stud.upb.ro", passwordEncoder.encode("Test_password1"));
        if (facultyCode != null) {
            account.setFaculty(facultyRepository.findByCodeIgnoreCase(facultyCode).orElseThrow());
        }
        return accountRepository.save(account);
    }

    private ResultActions createAs(Account account, String body) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/communities")
                .with(user(new CustomUserDetails(account)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /**
     * An ACS student creates a course community, a community without a kind, and one claiming to be a faculty.
     * Expected result: the first two sit under the ACS main community (COURSE, then CLUB); the third gets 400.
     */
    @Test
    @Transactional
    public void testStudentCommunityGoesUnderTheFacultyMainCommunity() throws Exception {
        Account ana = student("hier_ana", "ACS");

        createAs(ana, "{\"name\":\"hier_pl\",\"displayName\":\"PL course\",\"description\":\"d\",\"kind\":\"COURSE\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("COURSE"))
                .andExpect(jsonPath("$.parent").value("acs"))
                .andExpect(jsonPath("$.faculty").value("ACS"));
        createAs(ana, "{\"name\":\"hier_club\",\"displayName\":\"Club\",\"description\":\"d\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("CLUB"))
                .andExpect(jsonPath("$.parent").value("acs"));
        createAs(ana, "{\"name\":\"hier_fake\",\"displayName\":\"Fake\",\"description\":\"d\",\"kind\":\"FACULTY\"}")
                .andExpect(status().isBadRequest());
    }

    /**
     * The admin, who moderates every community, tries to delete the ACS main community.
     * Expected result: 400, and the community is still there.
     */
    @Test
    @Transactional
    public void testFacultyMainCommunityCannotBeDeleted() throws Exception {
        Account admin = student("hier_admin", null);
        admin.setRole("ADMIN");
        accountRepository.save(admin);

        // TR are cod de 2 litere: numele afișat e numele întreg, deci formularul (care îl trimite neschimbat) trece.
        mockMvc.perform(get("/api/v1/communities/{name}", "tr"))
                .andExpect(jsonPath("$.displayName").value("Transporturi"))
                .andExpect(jsonPath("$.faculty").value("TR"));
        mockMvc.perform(put("/api/v1/communities/{name}", "tr").with(user(new CustomUserDetails(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Transporturi\",\"description\":\"Edited by the admin\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(MockMvcRequestBuilders.delete("/api/v1/communities/{name}", "acs")
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isBadRequest());

        assertTrue(subredditRepository.existsByName("acs"));
    }

    /**
     * A student follows the ACS community twice, a visitor reads it, then the student unfollows.
     * Expected result: the count stays 1 after the second follow; the visitor sees 1 follower but not "following";
     * after unfollow the count is 0; following without logging in gets 401.
     */
    @Test
    @Transactional
    public void testFollowAndUnfollow() throws Exception {
        Account ana = student("follow_ana", "ETTI");
        UserDetails details = new CustomUserDetails(ana);

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(put("/api/v1/communities/{name}/follow", "acs").with(user(details)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.followerCount").value(1))
                    .andExpect(jsonPath("$.following").value(true));
        }
        mockMvc.perform(get("/api/v1/communities/{name}", "acs"))
                .andExpect(jsonPath("$.followerCount").value(1))
                .andExpect(jsonPath("$.creator").value(nullValue()))
                .andExpect(jsonPath("$.following").value(false));
        mockMvc.perform(MockMvcRequestBuilders.delete("/api/v1/communities/{name}/follow", "acs").with(user(details)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followerCount").value(0))
                .andExpect(jsonPath("$.following").value(false));
        mockMvc.perform(put("/api/v1/communities/{name}/follow", "acs"))
                .andExpect(status().isUnauthorized());
    }
}
