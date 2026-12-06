package com.upbunify.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
public class FacultyControllerIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    // Fără token: pagina de înregistrare o cere înainte ca studentul să aibă cont.
    @Test
    public void testListsAllFifteenFacultiesWithTheirDomains() throws Exception {
        mockMvc.perform(get("/api/v1/faculties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(15)))
                .andExpect(jsonPath("$[0].code").value("IE"))
                .andExpect(jsonPath("$[2].code").value("ACS"))
                .andExpect(jsonPath("$[2].domains[0]").value("stud.acs.upb.ro"))
                .andExpect(jsonPath("$[14].code").value("FAIMA"));
    }
}
