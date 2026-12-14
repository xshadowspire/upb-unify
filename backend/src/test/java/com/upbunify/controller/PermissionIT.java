package com.upbunify.controller;

import com.upbunify.model.Account;
import com.upbunify.model.Comment;
import com.upbunify.model.CustomUserDetails;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Faza 2, part 4 (architecture §6): everyone reads; only students of the community's faculty post, comment
 * and vote; the admin appoints faculty moderators, who may remove anyone's content in that faculty (delete stays
 * the author's).
 */
@AutoConfigureMockMvc
@Transactional
public class PermissionIT extends BaseIntegrationTest {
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

    private Account account(String username, String facultyCode) {
        Account account = new Account(username, username + "@stud.upb.ro", passwordEncoder.encode("Test_password1"));
        if (facultyCode != null) {
            account.setFaculty(facultyRepository.findByCodeIgnoreCase(facultyCode).orElseThrow());
        }
        account.setEmailVerifiedAt(Instant.now());
        return accountRepository.save(account);
    }

    private Account admin() {
        Account admin = account("perm_admin", null);
        admin.setRole("ADMIN");
        return accountRepository.save(admin);
    }

    private static RequestPostProcessor as(Account account) {
        return user(new CustomUserDetails(account));
    }

    private static MockHttpServletRequestBuilder remove(String target, UUID id, Account moderator) {
        return post("/api/v1/mod/" + target + "/" + id + "/remove").with(as(moderator))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Off topic\"}");
    }

    /** An ACS community with one post by an ACS student. */
    private Post acsPost(Account author) {
        Subreddit community = new Subreddit("perm_acs", "ACS only", author);
        community.setDisplayName("Perm ACS");
        subredditRepository.save(community);
        return postRepository.save(new Post("A post for ACS", "Some text", author, community));
    }

    /**
     * An ETTI student opens a post in an ACS community.
     * Expected result: they can read it (200, faculty ACS), but voting on the post or a comment, commenting,
     * posting, deleting and editing the community get 403.
     */
    @Test
    public void testStudentsOfAnotherFacultyReadButDoNotParticipate() throws Exception {
        Account ana = account("perm_ana", "ACS");
        Account mihai = account("perm_mihai", "ETTI");
        Post post = acsPost(ana);
        Comment comment = commentRepository.save(new Comment("A comment by Ana", ana, post));

        mockMvc.perform(get("/api/v1/posts/" + post.getId()).with(as(mihai)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.faculty").value("ACS"));
        mockMvc.perform(put("/api/v1/posts/" + post.getId() + "/vote").with(as(mihai))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voteType\":\"up\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/posts/" + post.getId() + "/comments").with(as(mihai))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Hello from ETTI\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/v1/posts").with(as(mihai))
                        .param("title", "ETTI post").param("content", "text").param("community", "perm_acs"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/posts/" + post.getId()).with(as(mihai)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/comments/" + comment.getId() + "/vote").with(as(mihai))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voteType\":\"up\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/communities/perm_acs").with(as(mihai))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"Taken over by ETTI\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/posts/" + post.getId() + "/vote").with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voteType\":\"up\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/comments/" + comment.getId() + "/vote").with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voteType\":\"down\"}"))
                .andExpect(status().isOk());
    }

    /**
     * The admin makes an ETTI student moderator of ACS, then removes them.
     * Expected result: only the admin may use /admin; while appointed, the moderator sees ACS in moderatorOf,
     * edits the ACS community and removes another student's post and comment (but cannot delete them); after removal,
     * both are forbidden again.
     */
    @Test
    public void testAdminAppointsAModeratorWhoRemovesOtherStudentsContent() throws Exception {
        Account ana = account("perm_ana", "ACS");
        Account mihai = account("perm_mihai", "ETTI");
        Account admin = admin();
        Post post = acsPost(ana);
        Post second = postRepository.save(new Post("Another post", "More text", ana, post.getSubreddit()));
        Comment comment = commentRepository.save(new Comment("A comment by Ana", ana, second));

        mockMvc.perform(get("/api/v1/admin/moderators").with(as(mihai))).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/admin/faculties/ACS/moderators/perm_mihai").with(as(mihai)))
                .andExpect(status().isForbidden());

        // The code is matched without case: "acs" is ACS.
        mockMvc.perform(put("/api/v1/admin/faculties/acs/moderators/perm_mihai").with(as(admin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/admin/moderators").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].faculty").value("ACS"))
                .andExpect(jsonPath("$[0].username").value("perm_mihai"));
        mockMvc.perform(get("/api/v1/auth/me").with(as(mihai)))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.moderatorOf[0]").value("ACS"));

        mockMvc.perform(put("/api/v1/communities/perm_acs").with(as(mihai))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"Edited by a moderator\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Edited by a moderator"));
        // Delete stays the author's; a moderator removes, with a reason the author sees.
        mockMvc.perform(delete("/api/v1/posts/" + post.getId()).with(as(mihai))).andExpect(status().isForbidden());
        mockMvc.perform(remove("posts", post.getId(), mihai)).andExpect(status().isNoContent());
        mockMvc.perform(remove("comments", comment.getId(), mihai)).andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/admin/faculties/ACS/moderators/perm_mihai").with(as(admin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(remove("posts", second.getId(), mihai)).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/communities/perm_acs").with(as(mihai))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"Still a moderator?\"}"))
                .andExpect(status().isForbidden());
        // Refuzul spune de ce, nu doar „Access denied”.
        mockMvc.perform(remove("comments", comment.getId(), mihai))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Only the faculty's moderators and the admin can moderate here"));
    }

    /**
     * The admin (no faculty) removes a post in an ACS community; a community made by the admin is open to all.
     * Expected result: 204 for the removal; an ETTI student may post in the admin's community.
     */
    @Test
    public void testAdminModeratesEverywhereAndItsCommunitiesAreOpen() throws Exception {
        Account ana = account("perm_ana", "ACS");
        Account mihai = account("perm_mihai", "ETTI");
        Account admin = admin();
        Post post = acsPost(ana);

        mockMvc.perform(remove("posts", post.getId(), admin)).andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/communities").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"perm_upb\",\"displayName\":\"All of UPB\",\"description\":\"Open to all\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.faculty").doesNotExist());
        mockMvc.perform(multipart("/api/v1/posts").with(as(mihai))
                        .param("title", "Hello UPB").param("content", "text").param("community", "perm_upb"))
                .andExpect(status().isCreated());
    }
}
