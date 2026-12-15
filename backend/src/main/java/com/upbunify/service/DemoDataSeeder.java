package com.upbunify.service;

import com.upbunify.model.Account;
import com.upbunify.model.Comment;
import com.upbunify.model.CommentVote;
import com.upbunify.model.CommunityKind;
import com.upbunify.model.MaterialDetails;
import com.upbunify.model.MaterialKind;
import com.upbunify.model.Post;
import com.upbunify.model.PostType;
import com.upbunify.model.PostVote;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.FacultyRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.PostVoteRepository;
import com.upbunify.repository.RefreshTokenRepository;
import com.upbunify.repository.SubredditRepository;
import com.upbunify.repository.VoteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.function.Consumer;

/**
 * Datele demo (profilul {@code demo}): contul de admin și trei comunități cu postări și comentarii, ca site-ul
 * să nu fie gol la prima vizită. Vizitatorii își fac conturile lor, cu un email UPB inventat și codul din Inbox demo.
 * La fiecare pornire se adaugă doar ce lipsește (o comunitate lipsă vine cu postările ei); ce au scris vizitatorii rămâne.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {

    static final String SEED_EMAIL_DOMAIN = "@seed.upb-unify.invalid";
    private static final Logger LOGGER = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final FacultyRepository facultyRepository;
    private final SubredditRepository subredditRepository;
    private final PostRepository postRepository;
    private final PostVoteRepository postVoteRepository;
    private final CommentRepository commentRepository;
    private final VoteRepository commentVoteRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transactionTemplate;
    private final String adminUsername;
    private final String adminEmail;
    private final String adminPassword;

    public DemoDataSeeder(AccountRepository accountRepository, FacultyRepository facultyRepository,
                          SubredditRepository subredditRepository, PostRepository postRepository,
                          PostVoteRepository postVoteRepository, CommentRepository commentRepository,
                          VoteRepository commentVoteRepository, RefreshTokenRepository refreshTokenRepository,
                          PasswordEncoder passwordEncoder, PlatformTransactionManager transactionManager,
                          @Value("${app.demo.admin.username}") String adminUsername,
                          @Value("${app.demo.admin.email}") String adminEmail,
                          @Value("${app.demo.admin.password}") String adminPassword) {
        this.accountRepository = accountRepository;
        this.facultyRepository = facultyRepository;
        this.subredditRepository = subredditRepository;
        this.postRepository = postRepository;
        this.postVoteRepository = postVoteRepository;
        this.commentRepository = commentRepository;
        this.commentVoteRepository = commentVoteRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.adminUsername = adminUsername;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    // Fiecare parte în tranzacția ei, iar o eroare doar se loghează: datele demo nu au voie să oprească site-ul.
    @Override
    public void run(ApplicationArguments args) {
        try {
            transactionTemplate.executeWithoutResult(status -> seedAdmin());
        } catch (RuntimeException exception) {
            LOGGER.error("Demo admin account not created", exception);
        }
        try {
            transactionTemplate.executeWithoutResult(status -> seedCommunities());
        } catch (RuntimeException exception) {
            LOGGER.error("Demo communities not created", exception);
        }
    }

    private void seedAdmin() {
        if (adminPassword == null || adminPassword.isBlank()) {
            LOGGER.warn("ADMIN_PASSWORD is not set, so there is no admin account");
            return;
        }
        accountRepository.findByUsernameIgnoreCase(adminUsername).ifPresentOrElse(existing -> {
            // Un vizitator care și-a luat deja numele nu devine admin.
            if (!"ADMIN".equals(existing.getRole())) {
                LOGGER.warn("The admin name '{}' belongs to a normal account; set ADMIN_USERNAME to another name", adminUsername);
            } else if (!passwordEncoder.matches(adminPassword, existing.getPassword())) {
                // ADMIN_PASSWORD câștigă mereu: o parolă schimbată din profil (sau aflată de altcineva) se pierde la
                // repornire, ca proprietarul să nu rămână pe dinafară. Ca la schimbarea parolei, sesiunile se închid.
                existing.setPassword(passwordEncoder.encode(adminPassword));
                accountRepository.save(existing);
                refreshTokenRepository.deleteAllForAccount(existing.getId());
                LOGGER.info("Demo admin password reset to ADMIN_PASSWORD");
            }
        }, () -> {
            Account admin = new Account(adminUsername, adminEmail, passwordEncoder.encode(adminPassword));
            admin.setRole("ADMIN");
            admin.setDisplayName("Admin UPB Unify");
            admin.setEmailVerifiedAt(Instant.now());
            accountRepository.save(admin);
            LOGGER.info("Demo admin account '{}' created", adminUsername);
        });
    }

    private void seedCommunities() {
        Account ana = student("ana_popescu", "Ana Popescu", "stud.acs.upb.ro");
        Account andrei = student("andrei_ionescu", "Andrei Ionescu", "stud.acs.upb.ro");
        Account vlad = student("vlad_stan", "Vlad Stan", "stud.acs.upb.ro");
        // lsac e un club ACS (îl creează Vlad), deci doar studenții ACS scriu și votează acolo.
        Account maria = student("maria_dumitru", "Maria Dumitru", "stud.acs.upb.ro");

        community("acs_an2", "ACS · Anul 2", "Teme, examene și orar pentru anul 2 la Automatică și Calculatoare.", CommunityKind.YEAR, ana, c -> {
            Post timetable = post(c, vlad, "Orarul pentru semestrul 2 e pe site-ul facultății",
                    "Dacă vrea cineva să facă schimb de grupă la laboratoare, scrieți aici grupa voastră și pe care o căutați.",
                    andrei);
            // Ca V12: un moderator a fixat-o sus în comunitate.
            timetable.setPinnedAt(Instant.now());
            comment(timetable, andrei, "Eu aș face schimb din 322CA în 321CA, dacă se poate.", null);

            Post homework = post(c, ana, "Cine mai lucrează la tema 1 la SD?",
                    "Am terminat partea cu listele înlănțuite, dar checker-ul îmi dă timeout la ultimele teste. "
                            + "Voi ce structură ați folosit pentru coadă?",
                    andrei, vlad);
            Comment answer = comment(homework, andrei, "Am avut același timeout: parcurgeam lista de la început la fiecare "
                    + "inserare. Cu un pointer la ultimul element a trecut tot.", null, ana, vlad);
            comment(homework, ana, "Mersi, asta era! Acum trec toate testele.", answer);
            comment(homework, vlad, "Atenție la deadline-ul hard, nu mai primește teme după el.", null);
        });

        community("pl", "PL · Proiectare Logică", "Laboratoare, circuite și pregătire pentru examenul de Proiectare Logică.", CommunityKind.COURSE, andrei, c -> {
            Post exam = post(c, ana, "Subiecte de anul trecut pentru parțial",
                    "Am strâns subiectele de la parțialul de anul trecut și le-am rezolvat cu grupa. "
                            + "Dacă găsiți greșeli, spuneți în comentarii.",
                    andrei, vlad);
            exam.setType(PostType.MATERIAL);
            exam.setMaterial(new MaterialDetails("Proiectare Logică", (short) 1, (short) 1, MaterialKind.EXAM));
            comment(exam, vlad, "La exercițiul 3 cred că lipsește un termen din forma canonică disjunctivă.", null, ana);

            Post karnaugh = post(c, andrei, "Cum minimizați funcțiile de 5 variabile cu diagrame Karnaugh?",
                    "La laborator am înțeles pentru 4 variabile, dar la 5 mă încurc la vecinătăți. Are cineva un exemplu?",
                    ana);
            Comment tip = comment(karnaugh, ana, "Gândește-o ca două diagrame de 4 variabile puse una peste alta: "
                    + "celulele aflate în aceeași poziție în cele două sunt vecine.", null, andrei, vlad);
            comment(karnaugh, andrei, "Acum are sens, mersi!", tip);
        });

        community("lsac", "LSAC", "Pentru cei interesați de Liga Studenților din Facultatea de Automatică și Calculatoare.", CommunityKind.CLUB, vlad, c -> {
            Post events = post(c, vlad, "Merge cineva la evenimentele LSAC săptămâna asta?",
                    "Aș vrea să mă implic ca voluntar, dar nu știu pe nimeni de acolo. Dacă mergeți, ne putem vedea înainte.",
                    ana, maria);
            Comment question = comment(events, maria, "Pot veni și cei din anul 1?", null, vlad);
            comment(events, vlad, "Din ce știu eu, da, evenimentele sunt deschise tuturor.", question, maria);
        });
    }

    /** Un student inventat, în contul căruia nu poate intra nimeni: parola e aleatoare și nu e salvată nicăieri. */
    private Account student(String username, String displayName, String emailDomain) {
        return accountRepository.findByUsernameIgnoreCase(username).orElseGet(() -> {
            byte[] secret = new byte[32];
            RANDOM.nextBytes(secret);
            Account account = new Account(username, username + SEED_EMAIL_DOMAIN,
                    passwordEncoder.encode(Base64.getEncoder().encodeToString(secret)));
            account.setDisplayName(displayName);
            account.setFaculty(facultyRepository.findByDomain(emailDomain).orElseThrow());
            account.setEmailVerifiedAt(Instant.now());
            return accountRepository.save(account);
        });
    }

    private void community(String name, String displayName, String description, CommunityKind kind,
                           Account creator, Consumer<Subreddit> content) {
        if (subredditRepository.existsByNameIgnoreCase(name)) {
            return;
        }
        Subreddit community = new Subreddit(name, description, creator);
        community.setDisplayName(displayName);
        // Ca SubredditService.createSubreddit: sub comunitatea principală a facultății (făcută de V11).
        community.setKind(kind);
        community.setParent(subredditRepository.findByFaculty_IdAndKind(creator.getFaculty().getId(), CommunityKind.FACULTY).orElseThrow());
        subredditRepository.save(community);
        content.accept(community);
        LOGGER.info("Demo community '{}' created", name);
    }

    // Ca PostService.createPost: autorul își votează postarea, iar comunitatea își numără postările.
    private Post post(Subreddit community, Account author, String title, String content, Account... upvoters) {
        Post post = postRepository.save(new Post(title, content, author, community));
        postVoteRepository.save(new PostVote(author, post, PostVote.UPVOTE));
        for (Account voter : upvoters) {
            postVoteRepository.save(new PostVote(voter, post, PostVote.UPVOTE));
        }
        community.setPostCount(community.getPostCount() + 1);
        return post;
    }

    // Ca CommentService.createComment: autorul își votează comentariul.
    private Comment comment(Post post, Account author, String content, Comment parent, Account... upvoters) {
        Comment comment = new Comment(content, author, post);
        if (parent != null) {
            parent.addReply(comment);
        }
        Comment saved = commentRepository.save(comment);
        commentVoteRepository.save(new CommentVote(saved, author, CommentVote.UPVOTE));
        for (Account voter : upvoters) {
            commentVoteRepository.save(new CommentVote(saved, voter, CommentVote.UPVOTE));
        }
        return saved;
    }
}
