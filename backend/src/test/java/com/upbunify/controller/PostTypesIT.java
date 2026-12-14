package com.upbunify.controller;

import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.Post;
import com.upbunify.model.PostType;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.SubredditRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Faza 3, block 2: discussions, materials and announcements, and the pinned posts and fresh announcements that
 * open a community's first page.
 */
@AutoConfigureMockMvc
@Transactional
public class PostTypesIT extends BaseIntegrationTest {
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
    private PasswordEncoder passwordEncoder;
    @Autowired
    private EntityManager entityManager;

    private Account account(String username, String facultyCode, String role) {
        Account account = new Account(username, username + "@stud.upb.ro", passwordEncoder.encode("Test_password1"));
        if (facultyCode != null) {
            account.setFaculty(facultyRepository.findByCodeIgnoreCase(facultyCode).orElseThrow());
        }
        account.setRole(role);
        account.setEmailVerifiedAt(Instant.now());
        return accountRepository.save(account);
    }

    private static RequestPostProcessor as(Account account) {
        return user(new CustomUserDetails(account));
    }

    private Subreddit acsCommunity(Account creator) {
        Subreddit community = new Subreddit("types_acs", "Post types", creator);
        community.setDisplayName("Types ACS");
        return subredditRepository.save(community);
    }

    /** A post written minutesAgo: in one transaction the saved times can be equal, so each test post gets its own. */
    private Post post(String title, Account author, Subreddit community, PostType type, int minutesAgo) {
        Post post = new Post(title, "Some text", author, community);
        post.setType(type);
        postRepository.saveAndFlush(post);
        entityManager.createNativeQuery("UPDATE posts SET created_at = now() - make_interval(mins => :minutes) WHERE id = :id")
                .setParameter("minutes", minutesAgo).setParameter("id", post.getId()).executeUpdate();
        return post;
    }

    /**
     * An ACS student posts a material, a broken material, a discussion with material fields and an announcement;
     * then a moderator of ACS posts the announcement.
     * Expected result: the material keeps its details, the broken one and an unknown type get 400, the discussion
     * drops the material fields, the student's announcement gets 403 and the moderator's gets 201.
     */
    @Test
    public void testMaterialsAndAnnouncements() throws Exception {
        Account ana = account("types_ana", "ACS", "USER");
        Account vlad = account("types_vlad", "ACS", "USER");
        Account admin = account("types_admin", null, "ADMIN");
        acsCommunity(ana);

        mockMvc.perform(multipart("/api/v1/posts").with(as(ana))
                        .param("title", "Lab 3 solved").param("community", "types_acs").param("type", "MATERIAL")
                        .param("courseName", " Proiectare Logică ").param("studyYear", "1").param("semester", "2")
                        .param("materialKind", "LAB"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("MATERIAL"))
                .andExpect(jsonPath("$.pinned").value(false))
                .andExpect(jsonPath("$.material.courseName").value("Proiectare Logică"))
                .andExpect(jsonPath("$.material.studyYear").value(1))
                .andExpect(jsonPath("$.material.semester").value(2))
                .andExpect(jsonPath("$.material.kind").value("LAB"));
        mockMvc.perform(multipart("/api/v1/posts").with(as(ana))
                        .param("title", "Lab 4 solved").param("community", "types_acs").param("type", "MATERIAL")
                        .param("courseName", "Proiectare Logică").param("studyYear", "1").param("materialKind", "LAB"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A material needs its course, year, semester and kind"));
        mockMvc.perform(multipart("/api/v1/posts").with(as(ana))
                        .param("title", "A quiz").param("community", "types_acs").param("type", "QUIZ"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/api/v1/posts").with(as(ana))
                        .param("title", "Just talking").param("community", "types_acs")
                        .param("courseName", "Proiectare Logică").param("studyYear", "1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("DISCUSSION"))
                .andExpect(jsonPath("$.material").doesNotExist());

        mockMvc.perform(multipart("/api/v1/posts").with(as(ana))
                        .param("title", "Exam moved").param("community", "types_acs").param("type", "ANNOUNCEMENT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(containsString("announcements")));
        mockMvc.perform(put("/api/v1/admin/faculties/acs/moderators/types_vlad").with(as(admin)))
                .andExpect(status().is2xxSuccessful());
        mockMvc.perform(multipart("/api/v1/posts").with(as(vlad))
                        .param("title", "Exam moved").param("community", "types_acs").param("type", "ANNOUNCEMENT"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ANNOUNCEMENT"));
    }

    /**
     * A community with an announcement from last week, one from today and three discussions; the admin pins posts.
     * Expected result: the first page starts with the pinned post and the fresh announcement and lists every post
     * once; a student cannot pin; pinning twice changes nothing; a 4th pin gets 400 until a pinned post is deleted;
     * unpinning works.
     */
    @Test
    public void testPinnedPostsAndFreshAnnouncementsComeFirst() throws Exception {
        Account ana = account("types_ana", "ACS", "USER");
        Account admin = account("types_admin", null, "ADMIN");
        Subreddit community = acsCommunity(ana);
        Post oldNews = post("Old announcement", admin, community, PostType.ANNOUNCEMENT, 8 * 24 * 60);
        Post first = post("First discussion", ana, community, PostType.DISCUSSION, 40);
        post("Fresh announcement", admin, community, PostType.ANNOUNCEMENT, 30);
        Post second = post("Second discussion", ana, community, PostType.DISCUSSION, 20);
        Post third = post("Third discussion", ana, community, PostType.DISCUSSION, 10);

        mockMvc.perform(put("/api/v1/posts/" + second.getId() + "/pin").with(as(ana)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/posts/" + first.getId() + "/pin").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(true));

        mockMvc.perform(get("/api/v1/communities/types_acs/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(contains("First discussion", "Fresh announcement",
                        "Third discussion", "Second discussion", "Old announcement")));

        mockMvc.perform(put("/api/v1/posts/" + second.getId() + "/pin").with(as(admin))).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/posts/" + third.getId() + "/pin").with(as(admin))).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/posts/" + third.getId() + "/pin").with(as(admin))).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/posts/" + oldNews.getId() + "/pin").with(as(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A community can have at most 3 pinned posts. Unpin one first."));

        // A removed post loses its Unpin button, so it must not keep one of the 3 places.
        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/mod/posts/" + second.getId() + "/remove").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Duplicate\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/v1/posts/" + oldNews.getId() + "/pin").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(true));

        mockMvc.perform(delete("/api/v1/posts/" + first.getId() + "/pin").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(false));
    }
}
