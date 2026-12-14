package com.upbunify.controller;

import com.jayway.jsonpath.JsonPath;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.AttachmentRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.service.AttachmentService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Faza 3, block 3: files of a material, from the upload to the download, the faculty library and the cleanup. */
@AutoConfigureMockMvc
@Transactional
public class AttachmentIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private FacultyRepository facultyRepository;
    @Autowired
    private SubredditRepository subredditRepository;
    @Autowired
    private AttachmentRepository attachmentRepository;
    @Autowired
    private AttachmentService attachmentService;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private EntityManager entityManager;

    private Account student(String username) {
        Account account = new Account(username, username + "@stud.acs.upb.ro", passwordEncoder.encode("Test_password1"));
        account.setFaculty(facultyRepository.findByCodeIgnoreCase("ACS").orElseThrow());
        account.setEmailVerifiedAt(Instant.now());
        return accountRepository.save(account);
    }

    private static RequestPostProcessor as(Account account) {
        return user(new CustomUserDetails(account));
    }

    private void community(Account creator) {
        Subreddit community = new Subreddit("files_acs", "Files", creator);
        community.setDisplayName("Files ACS");
        subredditRepository.save(community);
    }

    private String upload(Account owner, String name, byte[] content) throws Exception {
        String body = mockMvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", name, "application/octet-stream", content)).with(as(owner)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static MockMultipartHttpServletRequestBuilder material(String title, String... attachmentIds) {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/v1/posts");
        request.param("title", title).param("community", "files_acs").param("type", "MATERIAL")
                .param("courseName", "Proiectare Logică").param("studyYear", "1").param("semester", "1")
                .param("materialKind", "LECTURE");
        for (String id : attachmentIds) {
            request.param("attachmentIds", id);
        }
        return request;
    }

    /**
     * Ana uploads a PDF and a photo renamed .pdf, publishes a material with the PDF, then tries to use it again;
     * Vlad tries Ana's file; a discussion tries a file.
     * Expected result: the PDF is accepted with its name and type, the photo gets 400; the material lists the file;
     * using it twice, someone else's file and a file on a discussion get 400; the download is a 302 for a visitor;
     * the ACS library lists the material; once the post is deleted the file is gone (404).
     */
    @Test
    public void testFilesOfAMaterial() throws Exception {
        Account ana = student("files_ana");
        Account vlad = student("files_vlad");
        community(ana);
        byte[] pdf = "%PDF-1.4 notes".getBytes(StandardCharsets.US_ASCII);

        mockMvc.perform(multipart("/api/v1/uploads")
                        .file(new MockMultipartFile("file", "Curs 1.pdf", "application/pdf", pdf)).with(as(ana)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Curs 1.pdf"))
                .andExpect(jsonPath("$.mimeType").value("application/pdf"))
                .andExpect(jsonPath("$.size").value(pdf.length));
        mockMvc.perform(multipart("/api/v1/uploads").with(as(ana)).file(new MockMultipartFile("file", "photo.pdf",
                        "application/pdf", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4})))
                .andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/api/v1/uploads").file(new MockMultipartFile("file", "Curs 1.pdf", "application/pdf", pdf)))
                .andExpect(status().isUnauthorized());

        String file = upload(ana, "Curs 2.pdf", pdf);
        mockMvc.perform(get("/api/v1/attachments/" + file + "/download"))
                .andExpect(status().isNotFound());

        String post = JsonPath.read(mockMvc.perform(material("Curs 2", file).with(as(ana)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attachments[0].id").value(file))
                .andExpect(jsonPath("$.attachments[0].name").value("Curs 2.pdf"))
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(material("Curs 2 again", file).with(as(ana))).andExpect(status().isBadRequest());
        mockMvc.perform(material("Not mine", file).with(as(vlad))).andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/api/v1/posts").with(as(ana)).param("title", "Just talking")
                        .param("community", "files_acs").param("attachmentIds", upload(ana, "Curs 3.pdf", pdf)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Only materials can have files"));

        mockMvc.perform(get("/api/v1/attachments/" + file + "/download"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", startsWith("http://localhost/files/materials/")));
        mockMvc.perform(get("/api/v1/faculties/acs/materials"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + post + "')].attachments[0].name").value("Curs 2.pdf"));
        mockMvc.perform(get("/api/v1/faculties/nowhere/materials")).andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/posts/" + post).with(as(ana))).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/attachments/" + file + "/download")).andExpect(status().isNotFound());
    }

    /**
     * The admin hides Ana's material, then removes it.
     * Expected result: while it is hidden, a visitor and Vlad get 404 for its file, Ana and the admin get the link
     * (302); once it is removed, the file is deleted and nobody can download it.
     */
    @Test
    public void testFilesOfAHiddenOrRemovedMaterial() throws Exception {
        Account ana = student("files_ana");
        Account vlad = student("files_vlad");
        Account admin = student("files_admin");
        admin.setRole("ADMIN");
        accountRepository.save(admin);
        community(ana);
        String file = upload(ana, "Curs 4.pdf", "%PDF-1.4 notes".getBytes(StandardCharsets.US_ASCII));
        String post = JsonPath.read(mockMvc.perform(material("Curs 4", file).with(as(ana)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        String download = "/api/v1/attachments/" + file + "/download";

        mockMvc.perform(post("/api/v1/mod/posts/" + post + "/hide").with(as(admin))).andExpect(status().isNoContent());
        mockMvc.perform(get(download)).andExpect(status().isNotFound());
        mockMvc.perform(get(download).with(as(vlad))).andExpect(status().isNotFound());
        mockMvc.perform(get(download).with(as(ana))).andExpect(status().isFound());
        mockMvc.perform(get(download).with(as(admin))).andExpect(status().isFound());

        mockMvc.perform(post("/api/v1/mod/posts/" + post + "/remove").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Copied from a paid course\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(download).with(as(ana))).andExpect(status().isNotFound());
        assertFalse(attachmentRepository.existsById(UUID.fromString(file)));
    }

    /**
     * Two uploads that never reached a post, one from yesterday and one from now, then the daily cleanup.
     * Expected result: only yesterday's is deleted.
     */
    @Test
    public void testCleanupDeletesOnlyOldUnusedUploads() throws Exception {
        Account ana = student("files_ana");
        byte[] pdf = "%PDF-1.4 notes".getBytes(StandardCharsets.US_ASCII);
        UUID old = UUID.fromString(upload(ana, "old.pdf", pdf));
        UUID fresh = UUID.fromString(upload(ana, "fresh.pdf", pdf));
        entityManager.createNativeQuery("UPDATE attachments SET created_at = now() - interval '25 hours' WHERE id = :id")
                .setParameter("id", old).executeUpdate();

        attachmentService.deleteUnusedUploads();

        assertFalse(attachmentRepository.existsById(old));
        assertTrue(attachmentRepository.existsById(fresh));
    }
}
