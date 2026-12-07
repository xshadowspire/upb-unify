package com.upbunify.controller;

import com.jayway.jsonpath.JsonPath;
import com.upbunify.dto.AccountDto;
import com.upbunify.model.Account;
import com.upbunify.model.Comment;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.EmailVerification;
import com.upbunify.model.Post;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.EmailVerificationRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.SubredditRepository;
import jakarta.persistence.EntityManager;
import com.upbunify.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contains a set of integration tests for each method in AuthenticationController.
 */
@AutoConfigureMockMvc
public class AuthenticationControllerIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private StorageService storageService;
    @Autowired
    private SubredditRepository subredditRepository;
    @Autowired
    private PostRepository postRepository;
    @Autowired
    private CommentRepository commentRepository;
    @Autowired
    private EmailVerificationRepository verificationRepository;

    // Ca un student: înregistrare, codul din Inbox-ul demo, apoi tokenul de la /auth/verify.
    private String registerAndVerify(String username, String email) throws Exception {
        return JsonPath.read(signUp(username, email), "$.accessToken");
    }

    // Răspunsul întreg de la /auth/verify: { accessToken, refreshToken, user }.
    private String signUp(String username, String email) throws Exception {
        String verificationId = register(username, email);
        return sendCode(verificationId, codeFromDemoInbox(verificationId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        ResultActions result = mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    private String register(String username, String email) throws Exception {
        return JsonPath.read(mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"Test_password1\"}".formatted(username, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.verificationId");
    }

    // Cel mai nou email e primul; subiectul se termină cu codul.
    private String codeFromDemoInbox(String verificationId) throws Exception {
        String subject = JsonPath.read(mockMvc.perform(get("/api/v1/demo-inbox").param("requestId", verificationId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$[0].subject");
        return subject.substring(subject.length() - 6);
    }

    private ResultActions sendCode(String verificationId, String code) throws Exception {
        ResultActions result = mockMvc.perform(post("/api/v1/auth/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"verificationId\":\"%s\",\"code\":\"%s\"}".formatted(verificationId, code)));
        // Fiecare cerere reală are cache-ul JPA ei; în test îl golim, ca următoarea să citească încercările din baza de date.
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    private static String wrongCode(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    /**
     * Register a valid account.
     * Expected result: 201 with a verificationId and no token; the account waits for the email code.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testRegister() throws Exception {
        AccountDto.RegistrationRequest request = new AccountDto.RegistrationRequest();
        request.setUsername("test_user");
        request.setPassword("Test_password1");
        request.setEmail("test@stud.acs.upb.ro");


        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationId").exists())
                .andExpect(jsonPath("$.email").value("test@stud.acs.upb.ro"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());

        Account account = accountRepository.findByUsername("test_user").orElseThrow();
        assertEquals("ACS", account.getFaculty().getCode());
        assertNull(account.getEmailVerifiedAt());
    }

    /**
     * Register, try to log in, then confirm the email with the code from the demo inbox.
     * Expected result: login waits for the code (same verificationId, no second email), the code logs the
     * student in, and the code cannot be used twice.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testVerifyWithTheDemoInboxCode() throws Exception {
        String verificationId = register("new_student", "new@stud.acs.upb.ro");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new_student\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andExpect(jsonPath("$.verificationId").value(verificationId))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
        mockMvc.perform(get("/api/v1/demo-inbox").param("requestId", verificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].to").value("new@stud.acs.upb.ro"));

        String code = codeFromDemoInbox(verificationId);
        sendCode(verificationId, wrongCode(code))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CODE"))
                .andExpect(jsonPath("$.detail").value("Wrong code. You have 4 tries left."));
        String token = JsonPath.read(sendCode(verificationId, code)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("new_student"))
                .andReturn().getResponse().getContentAsString(), "$.accessToken");

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new_student\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isOk());
        sendCode(verificationId, code).andExpect(status().isNotFound());
    }

    /**
     * Send five wrong codes, then ask for a new code.
     * Expected result: the fifth wrong code ends the code (even the right one is refused), a new code waits a minute,
     * and the new code works.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testFiveWrongCodesEndTheCodeUntilANewOneIsSent() throws Exception {
        String verificationId = register("guess_user", "guess@stud.acs.upb.ro");
        String code = codeFromDemoInbox(verificationId);

        for (int left = 4; left >= 1; left--) {
            sendCode(verificationId, wrongCode(code))
                    .andExpect(jsonPath("$.code").value("INVALID_CODE"))
                    .andExpect(jsonPath("$.detail").value("Wrong code. You have " + left + (left == 1 ? " try" : " tries") + " left."));
        }
        sendCode(verificationId, wrongCode(code))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CODE_EXPIRED"));
        sendCode(verificationId, code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CODE_EXPIRED"));

        String resend = "{\"verificationId\":\"" + verificationId + "\"}";
        mockMvc.perform(post("/api/v1/auth/resend-code").contentType(MediaType.APPLICATION_JSON).content(resend))
                .andExpect(status().isTooManyRequests());
        // Un minut mai târziu:
        EmailVerification verification = verificationRepository.findById(UUID.fromString(verificationId)).orElseThrow();
        verification.setSentAt(Instant.now().minusSeconds(61));
        entityManager.flush();
        mockMvc.perform(post("/api/v1/auth/resend-code").contentType(MediaType.APPLICATION_JSON).content(resend))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/demo-inbox").param("requestId", verificationId))
                .andExpect(jsonPath("$.length()").value(2));
        sendCode(verificationId, codeFromDemoInbox(verificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists());
    }

    /**
     * Send the right code after its 15 minutes are over.
     * Expected result: 400 CODE_EXPIRED.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testExpiredCodeIsRefused() throws Exception {
        String verificationId = register("late_user", "late@stud.acs.upb.ro");
        String code = codeFromDemoInbox(verificationId);
        verificationRepository.findById(UUID.fromString(verificationId)).orElseThrow()
                .setExpiresAt(Instant.now().minusSeconds(1));
        entityManager.flush();

        sendCode(verificationId, code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CODE_EXPIRED"));
    }

    // Contul se face doar cu adresa de student UPB; facultatea vine din domeniu și apare în profil.
    @Test
    @Transactional
    public void testRegisterOnlyWithUpbAddress() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"outside_user\",\"email\":\"outside@gmail.com\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EMAIL_DOMAIN_NOT_ALLOWED"));
        assertFalse(accountRepository.existsByUsername("outside_user"));

        String token = registerAndVerify("etti_user", "etti@stud.etti.upb.ro");

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.faculty.code").value("ETTI"))
                .andExpect(jsonPath("$.faculty.domains").doesNotExist());
    }

    // Emailul merge la login în locul numelui, cu orice litere mari.
    @Test
    @Transactional
    public void testLoginWithEmail() throws Exception {
        registerAndVerify("mail_user", "mail@stud.acs.upb.ro");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Mail@Stud.ACS.upb.ro\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("mail_user"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"mail@stud.acs.upb.ro\",\"password\":\"Wrong_password1\"}"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Register the same name or email again with other letter case.
     * Expected result: 409 both times, so one student cannot hold two accounts.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testRegisterIgnoresLetterCase() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Case_User\",\"email\":\"Case@Stud.Acs.Upb.Ro\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("case@stud.acs.upb.ro"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"case_user\",\"email\":\"other@stud.acs.upb.ro\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"other_user\",\"email\":\"CASE@stud.acs.upb.ro\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isConflict());
    }

    /**
     * Login into an existent account, typing the name with other letter case (a phone capitalizes the first letter).
     * Expected result: returns an AuthResponse object with the stored name.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testLogin() throws Exception {
        AccountDto.LoginRequest request = new AccountDto.LoginRequest();
        request.setUsername("Test_user");
        request.setPassword("Test_password1");

        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("Test_password1"));
        account.setEmail("test@email.com");
        account.setEmailVerifiedAt(Instant.now());

        accountRepository.save(account);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("test_user"))
                .andExpect(jsonPath("$.accessToken").exists());
    }

    /**
     * Get the logged-in user profle from the security context.
     * Expected result: returns the logged-in UserProfile with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testGetCurrentUser() throws Exception {
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("Test_password1"));
        account.setEmail("test@email.com");

        accountRepository.save(account);
        UserDetails details = new CustomUserDetails(account);

        mockMvc.perform(get("/api/v1/auth/me")
                        .with(user(details)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("test_user"));
    }

    /**
     * Update the logged-in account.
     * Expected result: updates the logged in account with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testUpdateCurrentUser() throws Exception {
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("Test_password1"));
        account.setEmail("test@email.com");
        account.setDisplayName("Test user");

        accountRepository.save(account);
        UserDetails details = new CustomUserDetails(account);

        AccountDto.UpdateUserProfileRequest request = new AccountDto.UpdateUserProfileRequest();
        request.setDisplayName("New name");
        request.setAvatarUrl(storageService.publicUrl("images/avatar.jpg"));

        mockMvc.perform(put("/api/v1/auth/me")
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("New name"))
                .andExpect(jsonPath("$.avatarUrl").value(storageService.publicUrl("images/avatar.jpg")));

        Account updatedAccount = accountRepository.findByUsername("test_user")
                .orElseThrow(() -> new Exception());

        assertEquals("New name", updatedAccount.getDisplayName());
    }

    /**
     * Delete the logged-in account.
     * Expected result: account deleted with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testDeleteUser() throws Exception {
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("Test_password1"));
        account.setEmail("test@email.com");
        account.setDisplayName("Test user");

        accountRepository.save(account);
        UserDetails details = new CustomUserDetails(account);

        AccountDto.DeleteAccountRequest request = new AccountDto.DeleteAccountRequest();
        request.setPassword("Test_password1");

        mockMvc.perform(delete("/api/v1/auth/me")
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNoContent());

        // Recitim rândul din baza de date, nu din cache-ul JPA.
        entityManager.flush();
        entityManager.clear();
        Account deletedAccount = accountRepository.findById(account.getId())
                .orElseThrow(() -> new Exception());

        assertTrue(deletedAccount.isDeleted());
        // Numele și emailul se eliberează, ca studentul să-și poată face din nou cont.
        assertFalse(accountRepository.existsByUsername("test_user"));
        assertFalse(accountRepository.existsByEmail("test@email.com"));
    }

    /**
     * Delete an account that wrote a post and a comment, with another user's reply under the comment.
     * Expected result: the post and the comment show as [deleted], the other user's reply stays,
     * and the community no longer counts the post. The user's community with the post stays; their unused one is removed.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testDeleteUserMarksPostsAndCommentsDeletedButKeepsReplies() throws Exception {
        Account author = new Account("leaving_user", "leaving@email.com", passwordEncoder.encode("Test_password1"));
        Account other = new Account("other_user", "other@email.com", passwordEncoder.encode("Test_password1"));
        accountRepository.save(author);
        accountRepository.save(other);

        Subreddit subreddit = new Subreddit();
        subreddit.setName("test_sub");
        subreddit.setDisplayName("test sub");
        subreddit.setDescription("for testing");
        subreddit.setCreator(author);
        subreddit.setPostCount(1);
        subredditRepository.save(subreddit);
        Subreddit unused = new Subreddit();
        unused.setName("unused_sub");
        unused.setDisplayName("unused sub");
        unused.setDescription("never posted in");
        unused.setCreator(author);
        subredditRepository.save(unused);

        Post post = postRepository.save(new Post("A post", "Some text", author, subreddit));
        Comment comment = new Comment("A comment", author, post);
        commentRepository.save(comment);
        Comment reply = new Comment("A reply", other, post);
        reply.setParentComment(comment);
        commentRepository.save(reply);
        // Ca într-o cerere reală: postarea și comentariul nu sunt încărcate când se șterge contul.
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(delete("/api/v1/auth/me")
                        .with(user(new CustomUserDetails(author)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Test_password1\"}"))
                .andExpect(status().isNoContent());

        // Ștergerea folosește UPDATE-uri în masă: recitim din baza de date, nu din cache-ul JPA.
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/api/v1/posts/{id}", post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("[deleted]"))
                .andExpect(jsonPath("$.author").value("[deleted]"));
        mockMvc.perform(get("/api/v1/posts/{id}/comments", post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("[deleted]"))
                .andExpect(jsonPath("$[0].author").value("[deleted]"))
                .andExpect(jsonPath("$[0].replies[0].content").value("A reply"))
                .andExpect(jsonPath("$[0].replies[0].author").value("other_user"));
        assertEquals(0, subredditRepository.findById(subreddit.getId()).orElseThrow().getPostCount());
        assertFalse(subredditRepository.existsByName("unused_sub"));
    }

    /**
     * Change the password with a token, then use the old token again.
     * Expected result: the old token (e.g. one left on a lab computer) is rejected, the new one works.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testChangePasswordEndsOldSessions() throws Exception {
        String oldSession = signUp("lab_user", "lab@stud.acs.upb.ro");
        String oldToken = JsonPath.read(oldSession, "$.accessToken");

        String newSession = mockMvc.perform(put("/api/v1/auth/me/password")
                        .header("Authorization", "Bearer " + oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Test_password1\",\"newPassword\":\"New_password1\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newToken = JsonPath.read(newSession, "$.accessToken");
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk());
        // Calculatorul din laborator nu mai poate lua nici un access token nou.
        refresh(JsonPath.read(oldSession, "$.refreshToken")).andExpect(status().isUnauthorized());
        refresh(JsonPath.read(newSession, "$.refreshToken")).andExpect(status().isOk());
    }

    /**
     * Get a new access token with the refresh token, then use the old refresh token again: once within a minute
     * (the browser lost the answer), once after more than a minute (someone copied it).
     * Expected result: the first refresh gives new tokens; the repeat within a minute gets new tokens too and ends
     * nothing; the use after a minute is refused and every session of the account ends.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testRefreshRotatesTheTokenAndALateSecondUseEndsAllSessions() throws Exception {
        String first = JsonPath.read(signUp("refresh_user", "refresh@stud.acs.upb.ro"), "$.refreshToken");

        String body = refresh(first).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("refresh_user"))
                .andReturn().getResponse().getContentAsString();
        String second = JsonPath.read(body, "$.refreshToken");
        assertNotEquals(first, second);
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + JsonPath.read(body, "$.accessToken")))
                .andExpect(status().isOk());

        // F5 while the refresh was on its way: the same token comes back within a minute.
        String third = JsonPath.read(refresh(first).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.refreshToken");
        assertNotEquals(second, third);
        refresh(second).andExpect(status().isOk());

        entityManager.createQuery("UPDATE RefreshToken t SET t.usedAt = :old WHERE t.usedAt IS NOT NULL")
                .setParameter("old", Instant.now().minusSeconds(120))
                .executeUpdate();
        refresh(first).andExpect(status().isUnauthorized());
        refresh(third).andExpect(status().isUnauthorized());
    }

    /**
     * Log out, then try to refresh with the same token.
     * Expected result: 204, then 401.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testLogoutEndsTheSession() throws Exception {
        String refreshToken = JsonPath.read(signUp("logout_user", "logout@stud.acs.upb.ro"), "$.refreshToken");

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)))
                .andExpect(status().isNoContent());

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    /**
     * Refresh with an expired token and with a made-up one.
     * Expected result: both get 401.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testExpiredOrUnknownRefreshTokenIsRefused() throws Exception {
        String refreshToken = JsonPath.read(signUp("expired_user", "expired@stud.acs.upb.ro"), "$.refreshToken");
        entityManager.createQuery("UPDATE RefreshToken t SET t.expiresAt = :past")
                .setParameter("past", Instant.now().minusSeconds(1))
                .executeUpdate();

        refresh(refreshToken).andExpect(status().isUnauthorized());
        refresh("not-a-real-token").andExpect(status().isUnauthorized());
    }

    /**
     * Delete an account, then let someone else register the freed name.
     * Expected result: the deleted account's token does not log anyone into the new account.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testOldTokenDoesNotOpenNewAccountWithSameName() throws Exception {
        String oldToken = registerAndVerify("reused_name", "first@stud.acs.upb.ro");

        mockMvc.perform(delete("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Test_password1\"}"))
                .andExpect(status().isNoContent());

        register("reused_name", "second@stud.acs.upb.ro");

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Change the password for the logged-in account.
     * Expected result: password changed with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testChangePassword() throws Exception {
        Account account = new Account();
        account.setUsername("test_user");
        account.setPassword(passwordEncoder.encode("Test_password1"));
        account.setEmail("test@email.com");
        account.setDisplayName("Test user");

        accountRepository.save(account);
        UserDetails details = new CustomUserDetails(account);

        AccountDto.UpdatePasswordRequest request = new AccountDto.UpdatePasswordRequest();
        request.setCurrentPassword("Test_password1");
        request.setNewPassword("New_password1");

        mockMvc.perform(put("/api/v1/auth/me/password")
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists());

        Account updatedAccount = accountRepository.findByUsername("test_user")
                .orElseThrow(() -> new Exception());

        assertTrue(passwordEncoder.matches("New_password1", updatedAccount.getPassword()));
    }
}
