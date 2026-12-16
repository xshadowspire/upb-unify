package com.upbunify.controller;

import com.jayway.jsonpath.JsonPath;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.SubredditRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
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
 * Faza 4, block 4 (userflow §9): the admin finds accounts, suspends them for 1, 7 or 30 days or for good, and lifts the
 * suspension. A suspended account still logs in and reads, but cannot post, comment, vote, report or moderate. The
 * global Audit lists every decision, the admin's own included, with filters; the faculty's /mod log keeps only the
 * decisions on content.
 */
@AutoConfigureMockMvc
@Transactional
public class AdminIT extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private FacultyRepository facultyRepository;
    @Autowired
    private SubredditRepository subredditRepository;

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
        Account admin = account("adm_admin", null);
        admin.setRole("ADMIN");
        return accountRepository.save(admin);
    }

    private static RequestPostProcessor as(Account account) {
        return user(new CustomUserDetails(account));
    }

    /** A post in the ACS community adm_acs, made through the API so the community counts it. */
    private UUID acsPost(Account author, String title) throws Exception {
        if (subredditRepository.findByName("adm_acs").isEmpty()) {
            Subreddit community = new Subreddit("adm_acs", "ACS only", author);
            community.setDisplayName("Adm ACS");
            subredditRepository.save(community);
        }
        return UUID.fromString(JsonPath.read(newPost(author, title).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id"));
    }

    private ResultActions newPost(Account author, String title) throws Exception {
        return mockMvc.perform(multipart("/api/v1/posts").with(as(author))
                .param("title", title).param("content", "Some text").param("community", "adm_acs"));
    }

    private ResultActions comment(Account author, UUID post) throws Exception {
        return mockMvc.perform(post("/api/v1/posts/" + post + "/comments").with(as(author))
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"A comment\"}"));
    }

    private ResultActions community(Account creator, String name) throws Exception {
        return mockMvc.perform(post("/api/v1/communities").with(as(creator)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"displayName\":\"A club\",\"description\":\"For tests\"}"));
    }

    private ResultActions suspend(Account admin, String username, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/users/" + username + "/suspend").with(as(admin))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions audit(Account admin, String query) throws Exception {
        return mockMvc.perform(get("/api/v1/admin/audit?" + query).with(as(admin)));
    }

    /**
     * The admin appoints Bob moderator of ACS, then suspends Ana for 7 days and Bob for good; a student tries the
     * admin routes. Later the admin lifts Ana's suspension twice, and Bob's runs out.
     * Expected result: 403 for the student on /admin; 400 for 3 days, a missing reason and the admin account; 404 for
     * an unknown name. While suspended, Ana reads her post and sees suspendedUntil in /auth/me, but posting,
     * commenting, voting, reporting, editing her post, comment or club, making a community and deleting her account
     * (it would free her email for a new one) answer 403; she gets ACCOUNT_SUSPENDED with the reason. She may still
     * delete her empty club (204), which Bob may not (403). Bob can open the queue but not hide or pin (403,
     * "suspended" without a date). The search shows both. After the lift Ana comments again (201) and the second
     * lift changes nothing; after the end date Bob comments too.
     */
    @Test
    public void testASuspendedStudentReadsButCannotTakePart() throws Exception {
        Account admin = admin();
        Account ana = account("adm_ana", "ACS");
        Account bob = account("adm_bob", "ACS");
        Account ion = account("adm_ion", "ETTI");
        UUID anasPost = acsPost(ana, "Ana's post");
        UUID bobsPost = acsPost(bob, "Bob's post");
        String anasComment = JsonPath.read(comment(ana, bobsPost).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id").toString();
        community(ana, "adm_ana_club").andExpect(status().isCreated());
        mockMvc.perform(put("/api/v1/admin/faculties/ACS/moderators/adm_bob").with(as(admin)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/admin/users").with(as(ion))).andExpect(status().isForbidden());
        suspend(ion, "adm_ana", "{\"days\":7,\"reason\":\"Spam\"}").andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit").with(as(ion))).andExpect(status().isForbidden());
        suspend(admin, "adm_ana", "{\"days\":3,\"reason\":\"Spam\"}").andExpect(status().isBadRequest());
        suspend(admin, "adm_ana", "{\"days\":7,\"reason\":\" \"}").andExpect(status().isBadRequest());
        suspend(admin, "adm_admin", "{\"reason\":\"Oops\"}").andExpect(status().isBadRequest());
        suspend(admin, "adm_nobody", "{\"reason\":\"Spam\"}").andExpect(status().isNotFound());

        suspend(admin, "ADM_ANA", "{\"days\":7,\"reason\":\"Spam in every thread\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("adm_ana"))
                .andExpect(jsonPath("$.suspendedUntil").value(notNullValue()));
        suspend(admin, "adm_bob", "{\"reason\":\"Abused the moderator tools\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspendedUntil").value("9999-12-31T00:00:00Z"))
                .andExpect(jsonPath("$.moderatorOf[0]").value("ACS"));

        mockMvc.perform(get("/api/v1/posts/" + anasPost).with(as(ana))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").with(as(ana)))
                .andExpect(jsonPath("$.suspendedUntil").value(notNullValue()));
        newPost(ana, "Another post").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(startsWith("Your account is suspended until ")));
        comment(ana, bobsPost).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/comments/" + anasComment).with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Edited\"}"))
                .andExpect(status().isForbidden());
        community(ana, "adm_ana_second").andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/communities/adm_ana_club").with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"Edited\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/auth/me").with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"whatever\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("A suspended account can be deleted only after the suspension ends"));
        mockMvc.perform(put("/api/v1/posts/" + bobsPost + "/vote").with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voteType\":\"up\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/reports").with(as(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"POST\",\"targetId\":\"" + bobsPost + "\",\"reason\":\"SPAM\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/posts/" + anasPost).with(as(ana))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Edited title\"}"))
                .andExpect(status().isForbidden());
        String anas = mockMvc.perform(get("/api/v1/notifications").with(as(ana)))
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of("ACCOUNT_SUSPENDED"), JsonPath.read(anas, "$.items[*].type"));
        assertEquals("Spam in every thread", JsonPath.read(anas, "$.items[0].reason"));
        assertEquals((Object) null, JsonPath.read(anas, "$.items[0].actor"));

        mockMvc.perform(get("/api/v1/mod/ACS/reports").with(as(bob))).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/posts/" + anasPost + "/pin").with(as(bob))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/communities/adm_ana_club").with(as(bob))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/communities/adm_ana_club").with(as(ana))).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/mod/posts/" + anasPost + "/hide").with(as(bob))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Your account is suspended. You can still read."));

        String found = mockMvc.perform(get("/api/v1/admin/users?q=ADM_").with(as(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(List.of("adm_ion", "adm_bob", "adm_ana", "adm_admin"), JsonPath.read(found, "$[*].username"));
        assertEquals(List.of("ACS"), JsonPath.read(found, "$[1].moderatorOf"));
        assertEquals("9999-12-31T00:00:00Z", JsonPath.read(found, "$[1].suspendedUntil"));
        mockMvc.perform(get("/api/v1/admin/users?q=adm_ion@stud").with(as(admin)))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].faculty").value("ETTI"));

        for (int lift = 0; lift < 2; lift++) {
            mockMvc.perform(post("/api/v1/admin/users/adm_ana/unsuspend").with(as(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.suspendedUntil").value(nullValue()));
        }
        comment(ana, bobsPost).andExpect(status().isCreated());
        audit(admin, "action=UNSUSPEND").andExpect(jsonPath("$.items", hasSize(1)));

        bob.setSuspendedUntil(Instant.now().minusSeconds(60));
        comment(bob, anasPost).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/auth/me").with(as(bob)))
                .andExpect(jsonPath("$.suspendedUntil").value(nullValue()));
    }

    /**
     * Bob, moderator of ACS, hides Ana's post; the admin suspends Ana, lifts it and removes Bob as moderator.
     * Expected result: the Audit for the admin lists REVOKE_MOD, UNSUSPEND, SUSPEND and APPOINT_MOD, newest first,
     * with the account, the faculty and (for SUSPEND) the end date and reason; the filters on actor, action, faculty
     * and days narrow it, an unknown faculty is 404 and an unknown action 400. The ACS /mod log shows only the HIDE.
     */
    @Test
    public void testTheAuditListsEveryDecisionWithFilters() throws Exception {
        Account admin = admin();
        Account ana = account("adm_ana", "ACS");
        Account bob = account("adm_bob", "ACS");
        UUID anasPost = acsPost(ana, "Ana's post");
        mockMvc.perform(put("/api/v1/admin/faculties/ACS/moderators/adm_bob").with(as(admin)));
        mockMvc.perform(post("/api/v1/mod/posts/" + anasPost + "/hide").with(as(bob))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isNoContent());
        suspend(admin, "adm_ana", "{\"days\":1,\"reason\":\"Cool down\"}").andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/users/adm_ana/unsuspend").with(as(admin)));
        mockMvc.perform(delete("/api/v1/admin/faculties/ACS/moderators/adm_bob").with(as(admin)));

        String all = audit(admin, "actor=ADM_ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.nextCursor").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of("REVOKE_MOD", "UNSUSPEND", "SUSPEND", "APPOINT_MOD"), JsonPath.read(all, "$.items[*].action"));
        assertEquals(List.of("adm_bob", "adm_ana", "adm_ana", "adm_bob"), JsonPath.read(all, "$.items[*].account"));
        assertEquals(List.of("ACS", "ACS", "ACS", "ACS"), JsonPath.read(all, "$.items[*].faculty"));

        audit(admin, "action=SUSPEND&actor=adm_admin")
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].reason").value("Cool down"))
                .andExpect(jsonPath("$.items[0].until").value(notNullValue()))
                .andExpect(jsonPath("$.items[0].targetType").value(nullValue()));
        audit(admin, "actor=adm_bob")
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].action").value("HIDE"))
                .andExpect(jsonPath("$.items[0].postTitle").value("Ana's post"))
                .andExpect(jsonPath("$.items[0].faculty").value("ACS"));
        audit(admin, "actor=adm_admin&faculty=etti").andExpect(jsonPath("$.items", hasSize(0)));
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Bucharest"));
        audit(admin, "actor=adm_admin&from=" + today + "&to=" + today).andExpect(jsonPath("$.items", hasSize(4)));
        audit(admin, "actor=adm_admin&from=" + today.plusDays(1)).andExpect(jsonPath("$.items", hasSize(0)));
        audit(admin, "actor=adm_admin&to=" + today.minusDays(1)).andExpect(jsonPath("$.items", hasSize(0)));
        audit(admin, "faculty=NOPE").andExpect(status().isNotFound());
        audit(admin, "action=EXPLODE").andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/mod/ACS/log").with(as(admin)))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].action").value("HIDE"));
    }
}
