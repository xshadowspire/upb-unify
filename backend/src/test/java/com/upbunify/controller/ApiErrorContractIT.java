package com.upbunify.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Erorile API-ului v1 au forma ProblemDetail (RFC 9457) cu un câmp code stabil,
 * inclusiv cele produse de Spring Security și de Spring MVC, nu doar de serviciile noastre.
 */
@AutoConfigureMockMvc
public class ApiErrorContractIT extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    public void missingTokenOnProtectedRouteIs401Problem() throws Exception {
        mockMvc.perform(post("/api/v1/communities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.instance").value("/api/v1/communities"));
    }

    @Test
    public void unknownRouteIs404ProblemNot500() throws Exception {
        mockMvc.perform(get("/api/v1/does-not-exist").with(user("someone")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    public void invalidBodyIs400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .header("X-Forwarded-For", "10.9.8.7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"email\":\"not-an-email\",\"password\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'email')]").exists());
    }

    @Test
    public void oldUnprefixedRouteIsGone() throws Exception {
        mockMvc.perform(get("/posts").with(user("someone")))
                .andExpect(status().isNotFound());
    }

    @Test
    public void apiDocsStayAtTheRootAndListThePrefixedRoutes() throws Exception {
        // Swagger UI citește descrierea de aici, fără login.
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/posts']").exists());
    }
}
