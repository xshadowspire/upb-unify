package com.upbunify.service;

import com.upbunify.dto.NotificationDto;
import com.upbunify.dto.PageResponse;
import com.upbunify.exception.UnauthorizedException;
import com.upbunify.model.Account;
import com.upbunify.model.Comment;
import com.upbunify.model.CommunityKind;
import com.upbunify.model.Faculty;
import com.upbunify.model.Moderatable;
import com.upbunify.model.ModerationAction;
import com.upbunify.model.Notification;
import com.upbunify.model.NotificationType;
import com.upbunify.model.Post;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommentRepository;
import com.upbunify.repository.ModerationActionRepository;
import com.upbunify.repository.NotificationRepository;
import com.upbunify.repository.PostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Notificările (userflow §7). Cele pentru comentarii și anunțuri se scriu după commit, din createComment și
 * createPost (fără {@code @Transactional}): au tranzacția lor, iar o eroare aici doar se scrie în log.
 */
@Service
public class NotificationService {

    static final int PAGE_SIZE = 20;
    /** Câte id-uri se pot marca citite într-o cerere. */
    static final int MAX_READ_IDS = 100;
    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final AccountRepository accountRepository;
    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final ModerationActionRepository moderationActionRepository;
    private final TransactionTemplate transactionTemplate;

    public NotificationService(NotificationRepository notificationRepository, AccountRepository accountRepository,
                               CommentRepository commentRepository, PostRepository postRepository,
                               ModerationActionRepository moderationActionRepository,
                               PlatformTransactionManager transactionManager) {
        this.notificationRepository = notificationRepository;
        this.accountRepository = accountRepository;
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.moderationActionRepository = moderationActionRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /** Un comentariu nou: îl află autorul postării (comentariu de sus) sau al comentariului la care s-a răspuns. */
    public void commentCreated(UUID commentId) {
        write("comment " + commentId, () -> {
            Comment comment = commentRepository.findById(commentId).orElseThrow();
            Comment parent = comment.getParentComment();
            Account recipient = parent != null ? parent.getAuthor() : comment.getPost().getAuthor();
            if (recipient.isDeleted() || recipient.getId().equals(comment.getAuthor().getId())) {
                return;
            }
            NotificationType type = parent != null ? NotificationType.COMMENT_REPLY : NotificationType.POST_COMMENT;
            notificationRepository.save(new Notification(recipient, type, comment.getAuthor(), comment.getPost(), comment, null));
        });
    }

    /**
     * Un anunț nou: în comunitatea principală a facultății îl află toți studenții ei, oriunde altundeva doar
     * urmăritorii comunității (cei ai comunității principale îl află și ei, chiar din altă facultate).
     */
    public void announcementPosted(UUID postId) {
        write("announcement " + postId, () -> {
            Post post = postRepository.findByIdWithAuthorAndSubreddit(postId).orElseThrow();
            Subreddit community = post.getSubreddit();
            short facultyId = community.getKind() == CommunityKind.FACULTY ? community.getFaculty().getId() : 0;
            int sent = notificationRepository.insertAnnouncement(postId, post.getAuthor().getId(), community.getId(), facultyId);
            LOGGER.info("Announcement {} sent to {} accounts", postId, sent);
        });
    }

    /** În tranzacția numirii: un singur rând, iar dacă nu se poate scrie, numirea nu rămâne nici ea. */
    public void moderatorAppointed(Faculty faculty, Account account, Account admin) {
        if (!account.getId().equals(admin.getId())) {
            notificationRepository.save(new Notification(account, NotificationType.MOD_APPOINTED, admin, null, null, faculty));
        }
    }

    /** În tranzacția suspendării, ca la numire: contul află până când și de ce; adminul rămâne anonim. */
    public void accountSuspended(ModerationAction action) {
        notificationRepository.save(Notification.suspended(action));
    }

    /** După commit: autorul află că un moderator (sau ascunderea automată) i-a ascuns, scos sau restaurat conținutul. */
    public void contentModerated(Long actionId) {
        write("moderation " + actionId, () -> {
            ModerationAction action = moderationActionRepository.findById(actionId).orElseThrow();
            Moderatable target = action.getPost() != null ? action.getPost() : action.getComment();
            Account author = target.getAuthor();
            if (author == null || author.isDeleted() || target.isAuthoredBy(action.getActor())) {
                return;
            }
            notificationRepository.save(new Notification(author, action));
        });
    }

    /**
     * După commit: raportorii ale căror rapoarte le-a închis decizia află că s-a uitat un moderator (userflow §7),
     * fără ce a decis și fără numele lui. post e și la un comentariu, pentru link.
     */
    public void reportsReviewed(Long actionId, List<Long> reporterIds) {
        if (reporterIds.isEmpty()) {
            return;
        }
        write("reports closed by moderation " + actionId, () -> {
            ModerationAction action = moderationActionRepository.findById(actionId).orElseThrow();
            Comment comment = action.getComment();
            Post post = comment == null ? action.getPost() : comment.getPost();
            notificationRepository.saveAll(accountRepository.findAllById(reporterIds).stream()
                    // Nu și moderatorul care a decis, dacă raportase și el: nimeni nu e notificat de propriile acțiuni.
                    .filter(reporter -> !reporter.isDeleted()
                            && (action.getActor() == null || !reporter.getId().equals(action.getActor().getId())))
                    .map(reporter -> new Notification(reporter, NotificationType.REPORT_RESOLVED, null, post, comment, null))
                    .toList());
        });
    }

    private void write(String what, Runnable write) {
        try {
            transactionTemplate.executeWithoutResult(status -> write.run());
        } catch (RuntimeException exception) {
            LOGGER.warn("Notifications for {} were not saved", what, exception);
        }
    }

    /** O pagină din notificările contului, cele mai noi primele; cursorul e id-ul ultimei notificări primite. */
    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> page(String username, Long cursor) {
        List<Notification> found = notificationRepository.findPage(
                requireAccountId(username), cursor == null ? Long.MAX_VALUE : cursor, PageRequest.of(0, PAGE_SIZE + 1));
        String nextCursor = null;
        if (found.size() > PAGE_SIZE) {
            found = found.subList(0, PAGE_SIZE);
            nextCursor = found.getLast().getId().toString();
        }
        return new PageResponse<>(found.stream().map(NotificationDto::of).toList(), nextCursor);
    }

    @Transactional(readOnly = true)
    public long unreadCount(String username) {
        return notificationRepository.countUnread(requireAccountId(username));
    }

    /** Marchează citite notificările date ale contului, sau pe toate; ale altcuiva nu se schimbă. */
    @Transactional
    public void markRead(String username, List<Long> ids, boolean all) {
        Long accountId = requireAccountId(username);
        if (all) {
            notificationRepository.markAllRead(accountId, Instant.now());
        } else if (ids != null && !ids.isEmpty()) {
            if (ids.size() > MAX_READ_IDS) {
                throw new IllegalArgumentException("At most " + MAX_READ_IDS + " notifications at a time");
            }
            notificationRepository.markRead(accountId, ids, Instant.now());
        }
    }

    private Long requireAccountId(String username) {
        return accountRepository.findByUsername(username).map(Account::getId)
                .orElseThrow(() -> new UnauthorizedException("User not found"));
    }
}
