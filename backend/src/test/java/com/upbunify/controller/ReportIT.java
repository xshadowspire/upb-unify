package com.upbunify.controller;

import com.jayway.jsonpath.JsonPath;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.SubredditRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Faza 4, block 2 (architecture §8.4, userflow §8.1 and §11.2): any logged-in student reports a post or a comment
 * once; 10 open reports hide it; the faculty's moderators hide, remove (with a reason) and restore. HIDDEN is shown
 * only to the author and the moderators, REMOVED to nobody, and the author is notified each time.
 */
@AutoConfigureMockMvc
@Transactional
public class ReportIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private FacultyRepository facultyRepository;
    @Autowired
    private SubredditRepository subredditRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EntityManager entityManager;

    private Account account(String username, String facultyCode) {
        // Logged in with user(...), never with a password, so the hash is never checked.
        Account account = new Account(username, username + "@stud.upb.ro", "unused-hash");
        if (facultyCode != null) {
            account.setFaculty(facultyRepository.findByCodeIgnoreCase(facultyCode).orElseThrow());
        }
        account.setEmailVerifiedAt(Instant.now());
        return accountRepository.save(account);
    }

    private Account admin() {
        Account admin = account("rep_admin", null);
        admin.setRole("ADMIN");
        return accountRepository.save(admin);
    }

    private static RequestPostProcessor as(Account account) {
        return user(new CustomUserDetails(account));
    }

    /** A post in the ACS community rep_acs, made through the API so the community counts it. */
    private UUID acsPost(Account author, String title) throws Exception {
        if (subredditRepository.findByName("rep_acs").isEmpty()) {
            Subreddit community = new Subreddit("rep_acs", "ACS only", author);
            community.setDisplayName("Rep ACS");
            subredditRepository.save(community);
        }
        String body = mockMvc.perform(multipart("/api/v1/posts").with(as(author))
                        .param("title", title).param("content", "Some text").param("community", "rep_acs"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private ResultActions report(Account reporter, String type, UUID id) throws Exception {
        return mockMvc.perform(post("/api/v1/reports").with(as(reporter)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetType\":\"" + type + "\",\"targetId\":\"" + id + "\",\"reason\":\"SPAM\"}"));
    }

    private ResultActions moderate(Account moderator, String target, UUID id, String action, String reason)
            throws Exception {
        return mockMvc.perform(post("/api/v1/mod/" + target + "/" + id + "/" + action).with(as(moderator))
                .contentType(MediaType.APPLICATION_JSON)
                .content(reason == null ? "{}" : "{\"reason\":\"" + reason + "\"}"));
    }

    // From the database: the bulk UPDATE of post_count does not refresh the community already loaded in this test.
    private long postCount() {
        return jdbcTemplate.queryForObject("SELECT post_count FROM subreddits WHERE name = 'rep_acs'", Long.class);
    }

    // Flushed first: a decision closes the reports through the entities, written only when the test transaction flushes.
    private long reports(UUID post, String status) {
        entityManager.flush();
        return jdbcTemplate.queryForObject("SELECT count(*) FROM reports WHERE post_id = ? AND status = ?",
                Long.class, post, status);
    }

    /**
     * Ten students with accounts older than 3 days, the last one from ETTI, report Ana's post, and so does a newcomer
     * who signed up today; Ana reports her own post and one student reports twice.
     * Then the admin restores it.
     * Expected result: 201 for each report, 400 for Ana's own, 409 ALREADY_REPORTED for the repeat. The newcomer's
     * report does not count towards the 10, so the post stays public until the 10th older account reports. That report
     * hides the post: [removed] for a visitor, readable with status HIDDEN for Ana and the admin, gone from the
     * community feed and its post count; Ana gets a CONTENT_MODERATED notification; it takes no more reports.
     * Restore makes it public again, dismisses the 10 reports and counts it again.
     */
    @Test
    public void testTenReportsHideAPostUntilAModeratorLooksAtIt() throws Exception {
        Account ana = account("rep_ana", "ACS");
        Account admin = admin();
        UUID post = acsPost(ana, "Selling exam answers");
        Account[] students = new Account[10];
        for (int i = 0; i < students.length; i++) {
            students[i] = account("rep_student" + i, i == 9 ? "ETTI" : "ACS");
        }
        jdbcTemplate.update("UPDATE accounts SET created_at = now() - interval '30 days' WHERE username LIKE 'rep_student%'");
        Account newcomer = account("rep_newcomer", "ACS");

        report(ana, "POST", post).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("You cannot report your own post"));
        for (int i = 0; i < 9; i++) {
            report(students[i], "POST", post).andExpect(status().isCreated());
        }
        report(newcomer, "POST", post).andExpect(status().isCreated());
        report(students[0], "POST", post).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_REPORTED"));
        mockMvc.perform(get("/api/v1/posts/" + post)).andExpect(jsonPath("$.status").value("PUBLISHED"));
        assertEquals(1L, postCount());

        report(students[9], "POST", post).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/posts/" + post))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("[removed]"))
                .andExpect(jsonPath("$.author").value("[removed]"))
                .andExpect(jsonPath("$.status").value("REMOVED"));
        mockMvc.perform(get("/api/v1/posts/" + post).with(as(ana)))
                .andExpect(jsonPath("$.title").value("Selling exam answers"))
                .andExpect(jsonPath("$.status").value("HIDDEN"));
        mockMvc.perform(get("/api/v1/posts/" + post).with(as(admin))).andExpect(jsonPath("$.status").value("HIDDEN"));
        mockMvc.perform(get("/api/v1/communities/rep_acs/posts")).andExpect(jsonPath("$.items", hasSize(0)));
        assertEquals(0L, postCount());
        mockMvc.perform(get("/api/v1/notifications").with(as(ana)))
                .andExpect(jsonPath("$.items[0].type").value("CONTENT_MODERATED"))
                .andExpect(jsonPath("$.items[0].action").value("HIDE"))
                .andExpect(jsonPath("$.items[0].reason").value("Reported by 10 students"))
                .andExpect(jsonPath("$.items[0].postId").value(post.toString()));
        report(account("rep_late", "ACS"), "POST", post).andExpect(status().isBadRequest());

        moderate(admin, "posts", post, "restore", null).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/posts/" + post))
                .andExpect(jsonPath("$.title").value("Selling exam answers"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
        assertEquals(11L, reports(post, "DISMISSED"));
        assertEquals(1L, postCount());
        mockMvc.perform(get("/api/v1/notifications").with(as(ana)))
                .andExpect(jsonPath("$.items[0].action").value("RESTORE"));
        mockMvc.perform(get("/api/v1/notifications").with(as(newcomer)))
                .andExpect(jsonPath("$.items[0].type").value("REPORT_RESOLVED"));
    }

    /**
     * The admin hides Bob's comment, then hides and removes Ana's post; Bob tries to moderate and to vote.
     * Expected result: the hidden comment stays in the thread as [removed] (Bob still reads it, HIDDEN) and takes no
     * votes; a student gets 403; hiding twice, removing without a reason and restoring a removed post are 400;
     * hiding resolves the open report; a removed post is [removed] even for Ana; each author is notified with the
     * action and the reason; the admin still cannot delete someone else's post.
     */
    @Test
    public void testModeratorsHideRemoveAndRestore() throws Exception {
        Account ana = account("rep_ana", "ACS");
        Account bob = account("rep_bob", "ACS");
        Account admin = admin();
        UUID post = acsPost(ana, "First post");
        UUID other = acsPost(ana, "Second post");
        String created = mockMvc.perform(post("/api/v1/posts/" + other + "/comments").with(as(bob))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"A rude comment\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID comment = UUID.fromString(JsonPath.read(created, "$.id"));

        moderate(admin, "comments", comment, "hide", null).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/posts/" + other + "/comments"))
                .andExpect(jsonPath("$[0].content").value("[removed]"))
                .andExpect(jsonPath("$[0].status").value("REMOVED"));
        mockMvc.perform(get("/api/v1/posts/" + other + "/comments").with(as(bob)))
                .andExpect(jsonPath("$[0].content").value("A rude comment"))
                .andExpect(jsonPath("$[0].status").value("HIDDEN"));
        mockMvc.perform(put("/api/v1/comments/" + comment + "/vote").with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voteType\":\"up\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/notifications").with(as(bob)))
                .andExpect(jsonPath("$.items[0].action").value("HIDE"))
                .andExpect(jsonPath("$.items[0].commentId").value(comment.toString()));

        report(bob, "POST", post).andExpect(status().isCreated());
        moderate(bob, "posts", post, "hide", null).andExpect(status().isForbidden());
        moderate(admin, "posts", post, "hide", "Checking the source").andExpect(status().isNoContent());
        assertEquals(1L, reports(post, "RESOLVED"));
        moderate(admin, "posts", post, "hide", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cannot hide a post that is hidden"));

        moderate(admin, "posts", post, "remove", " ").andExpect(status().isBadRequest());
        moderate(admin, "posts", post, "remove", "Copied exam answers").andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/posts/" + post).with(as(ana)))
                .andExpect(jsonPath("$.title").value("[removed]"))
                .andExpect(jsonPath("$.status").value("REMOVED"));
        moderate(admin, "posts", post, "restore", null).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/notifications").with(as(ana)))
                .andExpect(jsonPath("$.items[0].action").value("REMOVE"))
                .andExpect(jsonPath("$.items[0].reason").value("Copied exam answers"))
                .andExpect(jsonPath("$.items[1].action").value("HIDE"))
                .andExpect(jsonPath("$.items[1].reason").value("Checking the source"));
        assertEquals(1L, postCount());

        mockMvc.perform(delete("/api/v1/posts/" + other).with(as(admin))).andExpect(status().isForbidden());
    }

    /**
     * Faza 4, block 3 (userflow §8.2): Bob and Cara report Ana's post, Cara and the ACS moderator report Bob's comment,
     * Bob reports a post that Ana then deletes; the moderator opens the queue, keeps the post and hides the comment, then
     * reads the log. An ETTI student and the ACS moderator on ETTI try the same.
     * Expected result: the queue has one row per target still there (not the deleted post), oldest first, with the
     * reasons counted and Bob's details; Keep leaves the post public, dismisses both reports, notifies Bob and Cara
     * (REPORT_RESOLVED) but not Ana, and cannot be repeated; hiding the comment from the queue notifies Cara even though
     * the comment is now hidden, but not the moderator who decided, and empties the queue; the log lists both decisions,
     * newest first, with the moderator's name and reason; anyone who is not a moderator of that faculty gets 403, an
     * unknown faculty 404.
     */
    @Test
    public void testTheQueueKeepsHidesAndLogsDecisions() throws Exception {
        Account ana = account("rep_ana", "ACS");
        Account bob = account("rep_bob", "ACS");
        Account cara = account("rep_cara", "ACS");
        Account eve = account("rep_eve", "ETTI");
        Account mod = account("rep_mod", "ACS");
        mockMvc.perform(put("/api/v1/admin/faculties/ACS/moderators/rep_mod").with(as(admin())))
                .andExpect(status().isNoContent());
        UUID post = acsPost(ana, "Course page link");
        UUID other = acsPost(ana, "Second post");
        String created = mockMvc.perform(post("/api/v1/posts/" + other + "/comments").with(as(bob))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Off topic again\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID comment = UUID.fromString(JsonPath.read(created, "$.id"));
        mockMvc.perform(post("/api/v1/reports").with(as(bob)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"POST\",\"targetId\":\"" + post + "\",\"reason\":\"SPAM\",\"details\":\"Ads\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/reports").with(as(cara)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"POST\",\"targetId\":\"" + post + "\",\"reason\":\"HARASSMENT\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/reports").with(as(cara)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"COMMENT\",\"targetId\":\"" + comment + "\",\"reason\":\"OFF_TOPIC\"}"))
                .andExpect(status().isCreated());
        report(mod, "COMMENT", comment).andExpect(status().isCreated());
        UUID gone = acsPost(ana, "Deleted later");
        report(bob, "POST", gone).andExpect(status().isCreated());
        mockMvc.perform(delete("/api/v1/posts/" + gone).with(as(ana))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/mod/ACS/reports").with(as(eve))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/mod/ETTI/reports").with(as(mod))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/mod/NOPE/reports").with(as(mod))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/mod/acs/reports").with(as(mod)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].targetType").value("POST"))
                .andExpect(jsonPath("$[0].id").value(post.toString()))
                .andExpect(jsonPath("$[0].postTitle").value("Course page link"))
                .andExpect(jsonPath("$[0].author").value("rep_ana"))
                .andExpect(jsonPath("$[0].status").value("PUBLISHED"))
                .andExpect(jsonPath("$[0].reports").value(2))
                .andExpect(jsonPath("$[0].reasons.SPAM").value(1))
                .andExpect(jsonPath("$[0].reasons.HARASSMENT").value(1))
                .andExpect(jsonPath("$[0].details[0]").value("Ads"))
                .andExpect(jsonPath("$[1].targetType").value("COMMENT"))
                .andExpect(jsonPath("$[1].postId").value(other.toString()))
                .andExpect(jsonPath("$[1].content").value("Off topic again"))
                .andExpect(jsonPath("$[1].author").value("rep_bob"));

        moderate(eve, "posts", post, "dismiss", null).andExpect(status().isForbidden());
        moderate(mod, "posts", post, "dismiss", "It is the official course page").andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/posts/" + post)).andExpect(jsonPath("$.status").value("PUBLISHED"));
        assertEquals(2L, reports(post, "DISMISSED"));
        moderate(mod, "posts", post, "dismiss", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("This post has no open reports to dismiss"));
        mockMvc.perform(get("/api/v1/notifications").with(as(bob)))
                .andExpect(jsonPath("$.items[0].type").value("REPORT_RESOLVED"))
                .andExpect(jsonPath("$.items[0].postId").value(post.toString()));
        mockMvc.perform(get("/api/v1/notifications").with(as(ana)))
                .andExpect(jsonPath("$.items[0].type").value("POST_COMMENT"));

        moderate(mod, "comments", comment, "hide", "Keep it on topic").andExpect(status().isNoContent());
        moderate(mod, "comments", comment, "dismiss", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cannot dismiss a comment that is hidden"));
        mockMvc.perform(get("/api/v1/notifications").with(as(cara)))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].type").value("REPORT_RESOLVED"))
                .andExpect(jsonPath("$.items[0].commentId").value(comment.toString()))
                .andExpect(jsonPath("$.items[1].postId").value(post.toString()));
        mockMvc.perform(get("/api/v1/notifications").with(as(mod)))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].type").value("MOD_APPOINTED"));
        mockMvc.perform(get("/api/v1/mod/ACS/reports").with(as(mod))).andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/v1/mod/ACS/log").with(as(eve))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/mod/ACS/log").with(as(mod)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("HIDE"))
                .andExpect(jsonPath("$.items[0].targetType").value("COMMENT"))
                .andExpect(jsonPath("$.items[0].commentId").value(comment.toString()))
                .andExpect(jsonPath("$.items[0].actor").value("rep_mod"))
                .andExpect(jsonPath("$.items[1].action").value("DISMISS"))
                .andExpect(jsonPath("$.items[1].reason").value("It is the official course page"))
                .andExpect(jsonPath("$.items[1].postTitle").value("Course page link"))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()));
    }

    /**
     * The ACS log holds 21 decisions on one post (written straight to the table); the admin reads it page by page.
     * Expected result: the first page has the 20 newest and a cursor, the second only the oldest and no cursor, so
     * nothing is shown twice or skipped.
     */
    @Test
    public void testTheLogPagesByTwenty() throws Exception {
        Account admin = admin();
        UUID post = acsPost(account("rep_ana", "ACS"), "Busy post");
        jdbcTemplate.update("""
                INSERT INTO moderation_actions (actor_id, action, post_id, faculty_id, reason)
                SELECT ?, 'HIDE', ?, f.id, 'decision ' || g FROM faculties f, generate_series(1, 21) g
                WHERE f.code = 'ACS' ORDER BY g""", admin.getId(), post);

        String first = mockMvc.perform(get("/api/v1/mod/ACS/log").with(as(admin)))
                .andExpect(jsonPath("$.items", hasSize(20)))
                .andExpect(jsonPath("$.items[0].reason").value("decision 21"))
                .andExpect(jsonPath("$.items[19].reason").value("decision 2"))
                .andReturn().getResponse().getContentAsString();
        String cursor = JsonPath.read(first, "$.nextCursor");
        mockMvc.perform(get("/api/v1/mod/ACS/log").param("cursor", cursor).with(as(admin)))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].reason").value("decision 1"))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()));
    }
}
