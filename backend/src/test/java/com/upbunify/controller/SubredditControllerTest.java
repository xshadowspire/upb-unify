package com.upbunify.controller;

import com.upbunify.config.JwtTokenProvider;
import com.upbunify.dto.SubredditDto;
import com.upbunify.mapper.SubredditMapper;
import com.upbunify.model.Account;
import com.upbunify.model.Subreddit;
import com.upbunify.service.SubredditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contains a set of unit tests for each method in SubredditController.
 */
@WebMvcTest(SubredditController.class)
@AutoConfigureMockMvc(addFilters = false)
public class SubredditControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private SubredditService subredditService;
    @MockitoBean
    private SubredditMapper subredditMapper;
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;
    @MockitoBean
    private UserDetailsService userDetailsService;

    // addFollows doar completează câmpuri; aici întoarce lista neschimbată, ca testele să vadă maparea.
    @BeforeEach
    public void setUp() {
        when(subredditService.addFollows(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    /**
     * Create a valid subreddit.
     * Expected result: returns the mocked SubredditResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testCreateNewSubreddit() throws Exception {
        SubredditDto.CreateSubredditRequest request = new SubredditDto.CreateSubredditRequest(
                "test_sub",
                "test sub",
                "for testing",
                null,
                null
        );

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("test sub");
        mockSubreddit.setDescription("for testing");

        SubredditDto.SubredditResponse response = new SubredditDto.SubredditResponse();
        response.setName("test_sub");
        response.setDisplayName("test sub");
        response.setDescription("for testing");

        when(subredditService.createSubreddit(request)).thenReturn(mockSubreddit);
        when(subredditMapper.mapToResponse(mockSubreddit)).thenReturn(response);

        mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/communities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("test_sub"));
    }

    /**
     * Get all subreddits.
     * Expected result: returns the list with the mocked SubredditResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testGetAllSubreddits() throws Exception {
        Subreddit mockSubreddit = new Subreddit();
        List<Subreddit> mockSubredditList = new ArrayList<>();
        mockSubredditList.add(mockSubreddit);

        SubredditDto.SubredditResponse response = new SubredditDto.SubredditResponse();
        response.setName("test_sub");;

        when(subredditService.getAllSubreddits()).thenReturn(mockSubredditList);
        when(subredditMapper.mapToResponse(mockSubreddit)).thenReturn(response);

        mockMvc.perform(get("/api/v1/communities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("test_sub"));
    }

    /**
     * Get subreddits by the creator's username.
     * Expected result: returns the list with the mocked SubredditResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testGetByCreator() throws Exception {
        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");

        List<Subreddit> mockSubredditList = new ArrayList<>();
        mockSubredditList.add(mockSubreddit);

        SubredditDto.SubredditResponse response = new SubredditDto.SubredditResponse();
        response.setName("test_sub");

        when(subredditService.getSubredditsByCreatorUsername("test_user")).thenReturn(mockSubredditList);
        when(subredditMapper.mapToResponse(mockSubreddit)).thenReturn(response);

        mockMvc.perform(get("/api/v1/communities/by-creator/{username}", "test_user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("test_sub"));
    }

    /**
     * Get subreddit by name.
     * Expected result: returns the mocked SubredditResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testGetSubredditByName() throws Exception {
        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");

        SubredditDto.SubredditResponse response = new SubredditDto.SubredditResponse();
        response.setName("test_sub");

        when(subredditService.getSubredditByName("test_sub")).thenReturn(mockSubreddit);
        when(subredditMapper.mapToResponse(mockSubreddit)).thenReturn(response);

        mockMvc.perform(get("/api/v1/communities/{name}", "test_sub"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("test_sub"));
    }

    /**
     * Edit an existing subreddit.
     * Expected result: returns the mocked SubredditResponse with no errors
     * @throws Exception
     */
    @Test
    public void testEditSubreddit() throws Exception {
        SubredditDto.EditSubredditRequest request = new SubredditDto.EditSubredditRequest(
                "test sub",
                "for testing",
                "iconurl.com"
        );

        Subreddit mockSubreddit = new Subreddit();
        mockSubreddit.setName("test_sub");
        mockSubreddit.setDisplayName("test sub");
        mockSubreddit.setDescription("for testing");

        SubredditDto.SubredditResponse response = new SubredditDto.SubredditResponse();
        response.setName("test_sub");
        response.setDisplayName("test sub");
        response.setDescription("for testing");

        when(subredditService.editSubreddit("test_sub", request)).thenReturn(mockSubreddit);
        when(subredditMapper.mapToResponse(mockSubreddit)).thenReturn(response);

        mockMvc.perform(MockMvcRequestBuilders.put("/api/v1/communities/{name}", "test_sub")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("test sub"));
    }

    /**
     * Delete a subreddit with no posts.
     * Expected result: subredditService.deleteSubreddit() invoked once.
     * @throws Exception
     */
    @Test
    public void testDeleteSubreddit() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.delete("/api/v1/communities/{name}", "test_sub"))
                .andExpect(status().isNoContent());

        verify(subredditService, times(1)).deleteSubreddit("test_sub");
    }
}
