package com.upbunify.controller;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Faza 3, block 4: the main feed's scopes (all, my faculty, following), sorts (new, hot, top) and type filter. */
@AutoConfigureMockMvc
@Transactional
public class FeedIT extends BaseIntegrationTest {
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

    private Subreddit community(String name, Account creator) {
        Subreddit community = new Subreddit(name, "Feed test", creator);
        community.setDisplayName(name);
        return subredditRepository.save(community);
    }

    /** A post written minutesAgo with |votes| up or down votes, each from its own account. */
    private Post post(String title, Subreddit community, Account author, PostType type, int minutesAgo, int votes) {
        Post post = new Post(title, "Some text", author, community);
        post.setType(type);
        postRepository.saveAndFlush(post);
        entityManager.createNativeQuery("UPDATE posts SET created_at = now() - make_interval(mins => :minutes) WHERE id = :id")
                .setParameter("minutes", minutesAgo).setParameter("id", post.getId()).executeUpdate();
        for (int i = 0; i < Math.abs(votes); i++) {
            Account voter = account("feed_v" + i + "_" + title.replace(' ', '_'), "ACS", "USER");
            entityManager.createNativeQuery("INSERT INTO post_votes (account_id, post_id, vote_type) VALUES (:a, :p, :v)")
                    .setParameter("a", voter.getId()).setParameter("p", post.getId())
                    .setParameter("v", (short) Integer.signum(votes)).executeUpdate();
        }
        return post;
    }

    private List<String> titles(String url, Account viewer) throws Exception {
        String body = mockMvc.perform(get(url).with(as(viewer)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.items[*].title");
    }

    /**
     * Ana follows one community with five posts of different ages and scores, then reads it sorted each way.
     * Expected result: NEW is newest first; HOT is score / (hours + 2)^1.5, so yesterday's +2 beats the +3 from
     * three days ago and the -1 from 5 minutes ago comes last; TOP is by score and leaves out the post older than
     * 7 days; the type filter keeps only the announcement; HOT read 2 at a time gives the same 5 posts once each.
     */
    @Test
    public void testSortsTypeFilterAndPages() throws Exception {
        Account ana = account("feed_ana", "ACS", "USER");
        Subreddit acs = community("feed_acs", ana);
        post("Disliked", acs, ana, PostType.DISCUSSION, 5, -1);
        post("Fresh", acs, ana, PostType.ANNOUNCEMENT, 10, 0);
        post("Yesterday liked", acs, ana, PostType.DISCUSSION, 24 * 60, 2);
        post("Old popular", acs, ana, PostType.DISCUSSION, 3 * 24 * 60, 3);
        post("Too old for top", acs, ana, PostType.DISCUSSION, 8 * 24 * 60, 5);
        mockMvc.perform(put("/api/v1/communities/feed_acs/follow").with(as(ana))).andExpect(status().isOk());

        assertEquals(List.of("Disliked", "Fresh", "Yesterday liked", "Old popular", "Too old for top"),
                titles("/api/v1/posts?scope=FOLLOWING", ana));
        assertEquals(List.of("Yesterday liked", "Old popular", "Too old for top", "Fresh", "Disliked"),
                titles("/api/v1/posts?scope=FOLLOWING&sort=HOT", ana));
        assertEquals(List.of("Old popular", "Yesterday liked", "Fresh", "Disliked"),
                titles("/api/v1/posts?scope=FOLLOWING&sort=TOP", ana));
        assertEquals(List.of("Fresh"), titles("/api/v1/posts?scope=FOLLOWING&type=ANNOUNCEMENT", ana));

        List<String> paged = new ArrayList<>();
        String cursor = null;
        do {
            var request = get("/api/v1/posts").with(as(ana)).param("scope", "FOLLOWING").param("sort", "HOT").param("limit", "2");
            if (cursor != null) {
                request.param("cursor", cursor);
            }
            String body = mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            paged.addAll(JsonPath.read(body, "$.items[*].title"));
            cursor = JsonPath.read(body, "$.nextCursor");
        } while (cursor != null);
        assertEquals(titles("/api/v1/posts?scope=FOLLOWING&sort=HOT", ana), paged);
    }

    /**
     * Ana (ACS) follows only an ETTI community; there is also an ACS community she does not follow.
     * Expected result: FACULTY has the ACS post and not the ETTI one, FOLLOWING has only the ETTI post, ALL has
     * both; a visitor gets 401 for FACULTY and FOLLOWING but can read ALL; the admin (no faculty) gets an empty
     * FACULTY feed; an unknown sort is 400.
     */
    @Test
    public void testScopes() throws Exception {
        Account ana = account("feed_scope_ana", "ACS", "USER");
        Account mihai = account("feed_scope_mihai", "ETTI", "USER");
        Account admin = account("feed_scope_admin", null, "ADMIN");
        post("ACS only", community("feed_scope_acs", ana), ana, PostType.DISCUSSION, 1, 0);
        post("ETTI followed", community("feed_scope_etti", mihai), mihai, PostType.DISCUSSION, 2, 0);
        mockMvc.perform(put("/api/v1/communities/feed_scope_etti/follow").with(as(ana))).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/posts").with(as(ana)).param("scope", "FACULTY").param("limit", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", hasItem("ACS only")))
                .andExpect(jsonPath("$.items[*].title", not(hasItem("ETTI followed"))));
        mockMvc.perform(get("/api/v1/posts").with(as(ana)).param("scope", "FOLLOWING"))
                .andExpect(jsonPath("$.items[*].title", contains("ETTI followed")));
        mockMvc.perform(get("/api/v1/posts").param("limit", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title", hasItems("ACS only", "ETTI followed")));

        mockMvc.perform(get("/api/v1/posts").param("scope", "FACULTY")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/posts").param("scope", "FOLLOWING")).andExpect(status().isUnauthorized());

        String adminFeed = mockMvc.perform(get("/api/v1/posts").with(as(admin)).param("scope", "FACULTY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andReturn().getResponse().getContentAsString();
        assertNull(JsonPath.read(adminFeed, "$.nextCursor"));

        mockMvc.perform(get("/api/v1/posts").param("sort", "BEST")).andExpect(status().isBadRequest());
    }
}
