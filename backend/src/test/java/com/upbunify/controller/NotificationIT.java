package com.upbunify.controller;

import com.jayway.jsonpath.JsonPath;
import com.upbunify.model.Account;
import com.upbunify.model.CommunityKind;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.Faculty;
import com.upbunify.model.Post;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.SubredditRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Faza 4, block 1: who gets a notification, reading them, and marking them read. */
@AutoConfigureMockMvc
@Transactional
public class NotificationIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private FacultyRepository facultyRepository;
    @Autowired
    private SubredditRepository subredditRepository;
    @Autowired
    private PostRepository postRepository;
    @Autowired
    private CommentRepository commentRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Account account(String username, String facultyCode, boolean verified) {
        Account account = new Account(username, username + "@stud.upb.ro", passwordEncoder.encode("Test_password1"));
        if (facultyCode != null) {
            account.setFaculty(facultyRepository.findByCodeIgnoreCase(facultyCode).orElseThrow());
        }
        account.setEmailVerifiedAt(verified ? Instant.now() : null);
        return accountRepository.save(account);
    }

    private static RequestPostProcessor as(Account account) {
        return user(new CustomUserDetails(account));
    }

    private String comment(Account author, UUID postId, String parentId) throws Exception {
        String body = parentId == null ? "{\"content\":\"Nice\"}" : "{\"content\":\"Thanks\",\"parentId\":\"" + parentId + "\"}";
        String response = mockMvc.perform(post("/api/v1/posts/" + postId + "/comments").with(as(author))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String notifications(Account reader) throws Exception {
        return mockMvc.perform(get("/api/v1/notifications").with(as(reader)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private long unread(Account reader) throws Exception {
        String body = mockMvc.perform(get("/api/v1/notifications/unread-count").with(as(reader)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.count")).longValue();
    }

    private void markRead(Account reader, String body) throws Exception {
        mockMvc.perform(post("/api/v1/notifications/read").with(as(reader))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNoContent());
    }

    /**
     * Bob comments on Ana's post, Ana answers him and also comments on her own post.
     * Expected result: Ana gets POST_COMMENT and Bob COMMENT_REPLY, nobody is told about their own comment; Bob
     * cannot mark Ana's notification read, Ana can; a deleted comment's notification disappears; visitors get 401.
     */
    @Test
    public void testCommentsAndReplies() throws Exception {
        Account ana = account("notif_ana", "ACS", true);
        Account bob = account("notif_bob", "ACS", true);
        Subreddit community = new Subreddit("notif_sub", "Notification test", ana);
        community.setDisplayName("notif_sub");
        subredditRepository.save(community);
        Post post = postRepository.save(new Post("Exam tips", "Some text", ana, community));

        String bobsComment = comment(bob, post.getId(), null);
        String reply = comment(ana, post.getId(), bobsComment);
        comment(ana, post.getId(), null);

        assertEquals(1, unread(ana));
        String anas = notifications(ana);
        assertEquals(List.of("POST_COMMENT"), JsonPath.read(anas, "$.items[*].type"));
        assertEquals("notif_bob", JsonPath.read(anas, "$.items[0].actor"));
        assertEquals("Exam tips", JsonPath.read(anas, "$.items[0].postTitle"));
        assertEquals("notif_sub", JsonPath.read(anas, "$.items[0].community"));
        assertEquals(bobsComment, JsonPath.read(anas, "$.items[0].commentId"));
        String bobs = notifications(bob);
        assertEquals(List.of("COMMENT_REPLY"), JsonPath.read(bobs, "$.items[*].type"));
        assertEquals(reply, JsonPath.read(bobs, "$.items[0].commentId"));

        int anasId = JsonPath.read(anas, "$.items[0].id");
        markRead(bob, "{\"ids\":[" + anasId + "]}");
        assertEquals(1, unread(ana));
        markRead(ana, "{\"ids\":[" + anasId + "]}");
        assertEquals(0, unread(ana));
        assertEquals(true, JsonPath.read(notifications(ana), "$.items[0].read"));

        commentRepository.findById(UUID.fromString(reply)).orElseThrow().softDelete();
        assertEquals(0, unread(bob));
        mockMvc.perform(get("/api/v1/notifications").with(as(bob))).andExpect(jsonPath("$.items", hasSize(0)));

        mockMvc.perform(get("/api/v1/notifications/unread-count")).andExpect(status().isUnauthorized());
    }

    /**
     * The admin makes Ana an ACS moderator, then Ana posts an announcement in the ACS main community and one in
     * a club only Dan (from ETTI) follows.
     * Expected result: Ana gets MOD_APPOINTED for ACS; the first announcement reaches every verified ACS student
     * and Dan, not the unverified one or another ETTI student; the club's announcement reaches only Dan; "all"
     * marks everything read.
     */
    @Test
    public void testAnnouncementsAndAppointment() throws Exception {
        Account admin = account("notif_admin", null, true);
        admin.setRole("ADMIN");
        Account ana = account("notif_mod", "ACS", true);
        Account cristi = account("notif_cristi", "ACS", true);
        Account unverified = account("notif_new", "ACS", false);
        Account dan = account("notif_dan", "ETTI", true);
        Account eva = account("notif_eva", "ETTI", true);
        Faculty acs = facultyRepository.findByCodeIgnoreCase("ACS").orElseThrow();
        Subreddit main = subredditRepository.findByFaculty_IdAndKind(acs.getId(), CommunityKind.FACULTY).orElseThrow();
        Subreddit club = new Subreddit("notif_club", "Notification test", ana);
        club.setDisplayName("notif_club");
        subredditRepository.save(club);

        mockMvc.perform(put("/api/v1/admin/faculties/ACS/moderators/notif_mod").with(as(admin)))
                .andExpect(status().is2xxSuccessful());
        String anas = notifications(ana);
        assertEquals(List.of("MOD_APPOINTED"), JsonPath.read(anas, "$.items[*].type"));
        assertEquals("ACS", JsonPath.read(anas, "$.items[0].faculty.code"));

        mockMvc.perform(put("/api/v1/communities/" + main.getName() + "/follow").with(as(dan))).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/communities/notif_club/follow").with(as(dan))).andExpect(status().isOk());
        mockMvc.perform(multipart("/api/v1/posts").with(as(ana)).param("title", "Exam moved")
                .param("community", main.getName()).param("type", "ANNOUNCEMENT")).andExpect(status().isCreated());
        mockMvc.perform(multipart("/api/v1/posts").with(as(ana)).param("title", "Club meeting")
                .param("community", "notif_club").param("type", "ANNOUNCEMENT")).andExpect(status().isCreated());

        assertEquals(List.of("Exam moved"), JsonPath.read(notifications(cristi), "$.items[*].postTitle"));
        assertEquals(List.of("Club meeting", "Exam moved"), JsonPath.read(notifications(dan), "$.items[*].postTitle"));
        assertEquals(List.of("NEW_ANNOUNCEMENT", "NEW_ANNOUNCEMENT"), JsonPath.read(notifications(dan), "$.items[*].type"));
        assertEquals(0, unread(unverified));
        assertEquals(0, unread(eva));
        assertEquals(1, unread(ana));

        markRead(dan, "{\"all\":true}");
        assertEquals(0, unread(dan));
    }
}
