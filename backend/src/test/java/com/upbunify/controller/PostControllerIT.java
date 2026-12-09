package com.upbunify.controller;

import com.upbunify.dto.UpdatePostRequest;
import com.upbunify.dto.VoteRequest;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.Post;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.util.TextFormatterUtil;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contains a set of integration tests for each method in PostController.
 */
@AutoConfigureMockMvc
public class PostControllerIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PostRepository postRepository;
    @Autowired
    private SubredditRepository subredditRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * Create a valid post.
     * Expected result: post persists with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testCreatePost() throws Exception {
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

        mockMvc.perform(multipart("/api/v1/posts")
                        .with(user(details))
                        .param("title", "test post")
                        .param("content", "test content")
                        .param("community", "test_sub"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("test post"));

        assertEquals("test post", postRepository.findAll().get(0).getTitle());
    }

    /**
     * Update an existing post.
     * Expected result: post updated with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testUpdatePost() throws Exception {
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

        Post post = new Post();
        post.setTitle("test_post");
        post.setContent("test_content");
        post.setSubreddit(subreddit);
        post.setAuthor(account);
        postRepository.save(post);
        UUID postId = postRepository.findAll().get(0).getId();

        UpdatePostRequest request = new UpdatePostRequest();
        request.setTitle("new_title");
        request.setContent("new_content");

        mockMvc.perform(MockMvcRequestBuilders.put("/api/v1/posts/{id}", postId)
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("new_title"))
                .andExpect(jsonPath("$.content").value("new_content"));

        assertEquals("new_title", postRepository.findAll().get(0).getTitle());

        // Ca formularul de editare: un titlu salvat cu 80 de litere îngroșate (160 de char-uri) revine neschimbat.
        String boldTitle = TextFormatterUtil.formatText("/b{" + "a".repeat(80) + "}");
        request.setTitle(boldTitle);
        mockMvc.perform(MockMvcRequestBuilders.put("/api/v1/posts/{id}", postId)
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(boldTitle));
    }

    /**
     * Delete an existing post.
     * Expected result: post deleted with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testDeletePost() throws Exception {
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

        Post post = new Post();
        post.setTitle("test_post");
        post.setContent("test_content");
        post.setSubreddit(subreddit);
        post.setAuthor(account);
        postRepository.save(post);
        UUID postId = postRepository.findAll().get(0).getId();

        mockMvc.perform(MockMvcRequestBuilders.delete("/api/v1/posts/{id}", postId)
                        .with(user(details)))
                .andExpect(status().isNoContent());

        assertTrue(postRepository.findAll().get(0).isDeleted());
    }

    /**
     * Get all posts.
     * Expected result: returns a list of PostResponse objects for all posts with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testGetPosts() throws Exception {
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

        Post post = new Post();
        post.setTitle("test_post");
        post.setContent("test_content");
        post.setSubreddit(subreddit);
        post.setAuthor(account);
        postRepository.save(post);

        Post second = new Post();
        second.setTitle("second_post");
        second.setContent("test_content");
        second.setSubreddit(subreddit);
        second.setAuthor(account);
        postRepository.save(second);

        Post deleted = new Post();
        deleted.setTitle("deleted_post");
        deleted.setContent("test_content");
        deleted.setSubreddit(subreddit);
        deleted.setAuthor(account);
        deleted.softDelete();
        // Written to the database before the request: the feed is a native SQL query over what is already there.
        postRepository.saveAndFlush(deleted);

        // Pagini de câte o postare: două postări vizibile = două pagini, iar cea ștearsă nu apare deloc.
        String firstPage = mockMvc.perform(get("/api/v1/posts").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.nextCursor").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String firstTitle = JsonPath.read(firstPage, "$.items[0].title");
        String cursor = JsonPath.read(firstPage, "$.nextCursor");

        mockMvc.perform(get("/api/v1/posts").param("limit", "1").param("cursor", cursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value(not(firstTitle)))
                .andExpect(jsonPath("$.items[0].title").value(not("deleted_post")))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()));
        assertNotEquals("deleted_post", firstTitle);
    }

    /**
     * Get posts by subreddit name.
     * Expected result: returns a list of PostResponse objects from the corresponding subreddit with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testGetSubredditPosts() throws Exception {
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

        Post post = new Post();
        post.setTitle("test_post");
        post.setContent("test_content");
        post.setSubreddit(subreddit);
        post.setAuthor(account);
        postRepository.save(post);

        mockMvc.perform(get("/api/v1/communities/{name}/posts", "test_sub"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("test_post"));
    }

    /**
     * Get post by ID.
     * Expected result: returns the PostResponse with the corresponding ID with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testGetPostById() throws Exception {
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

        Post post = new Post();
        post.setTitle("test_post");
        post.setContent("test_content");
        post.setSubreddit(subreddit);
        post.setAuthor(account);
        postRepository.save(post);
        UUID postId = postRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/v1/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("test_post"));
    }

    /**
     * Leave a valid vote on a post.
     * Expected result: returns a valid VoteResponse with no errors.
     * @throws Exception
     */
    @Test
    @Transactional
    public void testVoteOnPost() throws Exception {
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

        Post post = new Post();
        post.setTitle("test_post");
        post.setContent("test_content");
        post.setSubreddit(subreddit);
        post.setAuthor(account);
        postRepository.save(post);
        UUID postId = postRepository.findAll().get(0).getId();

        VoteRequest request = new VoteRequest("up");

        mockMvc.perform(MockMvcRequestBuilders.put("/api/v1/posts/{id}/vote", postId)
                        .with(user(details))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userVote").value("up"));
    }
}
