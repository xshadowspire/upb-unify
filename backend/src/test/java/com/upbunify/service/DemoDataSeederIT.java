package com.upbunify.service;

import com.upbunify.controller.BaseIntegrationTest;
import com.upbunify.model.Account;
import com.upbunify.model.CommunityKind;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.PostVoteRepository;
import com.upbunify.repository.RefreshTokenRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.repository.VoteRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The demo data from DemoDataSeeder. The seeder is built by hand (the tests run without the demo profile),
 * and each test runs in a transaction that is rolled back, so the other tests never see the demo data.
 */
@Transactional
public class DemoDataSeederIT extends BaseIntegrationTest {
    private static final List<String> COMMUNITIES = List.of("acs_an2", "pl", "lsac");

    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private FacultyRepository facultyRepository;
    @Autowired
    private SubredditRepository subredditRepository;
    @Autowired
    private PostRepository postRepository;
    @Autowired
    private PostVoteRepository postVoteRepository;
    @Autowired
    private CommentRepository commentRepository;
    @Autowired
    private VoteRepository commentVoteRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private RefreshTokenService refreshTokenService;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private EntityManager entityManager;

    private void startWithAdminPassword(String adminPassword) {
        new DemoDataSeeder(accountRepository, facultyRepository, subredditRepository, postRepository,
                postVoteRepository, commentRepository, commentVoteRepository, refreshTokenRepository, passwordEncoder,
                transactionManager,
                "admin", "admin@upb-unify.invalid", adminPassword).run(null);
        entityManager.flush();
        entityManager.clear();
    }

    private long seededPosts() {
        return entityManager.createQuery("SELECT count(p) FROM Post p WHERE p.subreddit.name IN :names", Long.class)
                .setParameter("names", COMMUNITIES).getSingleResult();
    }

    private long seededComments() {
        return entityManager.createQuery("SELECT count(c) FROM Comment c WHERE c.post.subreddit.name IN :names", Long.class)
                .setParameter("names", COMMUNITIES).getSingleResult();
    }

    /**
     * Start twice with the demo profile.
     * Expected result: the admin can log in with ADMIN_PASSWORD; the three communities have their posts,
     * comments and post counts; the second start adds nothing.
     */
    @Test
    public void testSeedsTheAdminAndTheCommunitiesOnlyOnce() {
        startWithAdminPassword("Admin_password1");
        startWithAdminPassword("Admin_password1");

        Account admin = accountRepository.findByUsername("admin").orElseThrow();
        assertEquals("ADMIN", admin.getRole());
        assertTrue(passwordEncoder.matches("Admin_password1", admin.getPassword()));
        assertNotNull(admin.getEmailVerifiedAt());

        assertEquals(2, subredditRepository.findByName("acs_an2").orElseThrow().getPostCount());
        assertEquals(2, subredditRepository.findByName("pl").orElseThrow().getPostCount());
        assertEquals(1, subredditRepository.findByName("lsac").orElseThrow().getPostCount());
        Subreddit year = subredditRepository.findByName("acs_an2").orElseThrow();
        assertEquals(CommunityKind.YEAR, year.getKind());
        assertEquals("acs", year.getParent().getName());
        assertEquals(5, seededPosts());
        assertEquals(9, seededComments());

        Account ana = accountRepository.findByUsername("ana_popescu").orElseThrow();
        assertEquals("ACS", ana.getFaculty().getCode());
        assertTrue(ana.getEmail().endsWith(DemoDataSeeder.SEED_EMAIL_DOMAIN));
    }

    /**
     * The admin is logged in, then the server starts again with another ADMIN_PASSWORD
     * (the owner changed it in .env, or the admin password was changed from the profile).
     * Expected result: the admin password is the new ADMIN_PASSWORD and the admin's sessions are closed.
     */
    @Test
    public void testAdminPasswordComesFromAdminPasswordAtEveryStart() {
        startWithAdminPassword("Admin_password1");
        Account admin = accountRepository.findByUsername("admin").orElseThrow();
        refreshTokenService.issue(admin);

        startWithAdminPassword("Admin_password2");

        assertTrue(passwordEncoder.matches("Admin_password2", accountRepository.findByUsername("admin").orElseThrow().getPassword()));
        assertEquals(0L, entityManager.createQuery("SELECT count(t) FROM RefreshToken t WHERE t.account.id = :id", Long.class)
                .setParameter("id", admin.getId()).getSingleResult());
    }

    /**
     * A visitor registered the name "admin" before the first start with the demo profile.
     * Expected result: the visitor's account stays a normal account with its own password.
     */
    @Test
    public void testDoesNotPromoteAVisitorWhoTookTheAdminName() {
        Account visitor = new Account("admin", "admin@stud.acs.upb.ro", passwordEncoder.encode("Visitor_password1"));
        visitor.setEmailVerifiedAt(Instant.now());
        accountRepository.save(visitor);

        startWithAdminPassword("Admin_password1");

        Account account = accountRepository.findByUsername("admin").orElseThrow();
        assertEquals("USER", account.getRole());
        assertTrue(passwordEncoder.matches("Visitor_password1", account.getPassword()));
    }

    /**
     * Start without ADMIN_PASSWORD.
     * Expected result: no admin account, but the communities are there.
     */
    @Test
    public void testNoAdminWithoutPassword() {
        startWithAdminPassword("");

        assertTrue(accountRepository.findByUsername("admin").isEmpty());
        assertTrue(subredditRepository.existsByName("lsac"));
    }
}
