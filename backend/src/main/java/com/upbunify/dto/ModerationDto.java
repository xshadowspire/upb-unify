package com.upbunify.dto;

import com.upbunify.model.Account;
import com.upbunify.model.Comment;
import com.upbunify.model.ContentStatus;
import com.upbunify.model.Moderatable;
import com.upbunify.model.ModerationAction;
import com.upbunify.model.ModerationActionType;
import com.upbunify.model.Post;
import com.upbunify.model.Report;
import com.upbunify.model.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

public class ModerationDto {

    public enum TargetType { POST, COMMENT }

    /** POST /reports: ce se raportează și de ce; details e opțional. */
    public record ReportRequest(
            @NotNull TargetType targetType,
            @NotNull UUID targetId,
            @NotNull ReportReason reason,
            @Size(max = 500) String details) {
    }

    /** POST /mod/...: motivul, pe care îl vede autorul; obligatoriu doar la remove. */
    public record ModerationRequest(@Size(max = 500) String reason) {
    }

    /**
     * Un rând din coada /mod (userflow §8.2): o țintă cu toate rapoartele ei deschise, motivele numărate și detaliile
     * scrise de raportori. content e textul întreg, ca moderatorul să-l poată citi; author e null când contul s-a șters.
     */
    public record QueueItem(TargetType targetType, UUID id, UUID postId, String postTitle, String content,
                            String community, String author, ContentStatus status, int reports,
                            Map<ReportReason, Long> reasons, List<String> details, Instant firstReportedAt) {

        /** reports sunt toate ale aceleiași ținte, cel mai vechi primul. */
        public static QueueItem of(List<Report> reports) {
            Report first = reports.getFirst();
            Comment comment = first.getComment();
            Post post = comment == null ? first.getPost() : comment.getPost();
            Moderatable target = comment == null ? post : comment;
            Account author = target.getAuthor();
            return new QueueItem(
                    comment == null ? TargetType.POST : TargetType.COMMENT,
                    target.getId(),
                    post.getId(),
                    post.getTitle(),
                    comment == null ? post.getContent() : comment.getContent(),
                    post.getSubreddit().getName(),
                    author == null || author.isDeleted() ? null : author.getUsername(),
                    target.getStatus(),
                    reports.size(),
                    reports.stream().collect(Collectors.groupingBy(Report::getReason,
                            () -> new EnumMap<>(ReportReason.class), Collectors.counting())),
                    reports.stream().map(Report::getDetails).filter(Objects::nonNull).toList(),
                    first.getCreatedAt());
        }
    }

    /** Un rând din jurnal: actor e null la ascunderea automată și „[deleted]” când contul moderatorului s-a șters. */
    /**
     * Un rând din jurnal. La acțiunile adminului pe un cont (Audit) ținta e account, iar câmpurile postării sunt
     * null; until e doar la SUSPEND (9999-12-31 = permanent).
     */
    public record LogEntry(Long id, ModerationActionType action, String actor, Instant createdAt, String reason,
                           TargetType targetType, UUID postId, UUID commentId, String postTitle, String community,
                           String faculty, String account, Instant until) {

        public static LogEntry of(ModerationAction entry) {
            Comment comment = entry.getComment();
            Post post = comment == null ? entry.getPost() : comment.getPost();
            return new LogEntry(
                    entry.getId(),
                    entry.getAction(),
                    name(entry.getActor()),
                    entry.getCreatedAt(),
                    entry.getReason(),
                    post == null ? null : comment == null ? TargetType.POST : TargetType.COMMENT,
                    post == null ? null : post.getId(),
                    comment == null ? null : comment.getId(),
                    post == null ? null : post.getTitle(),
                    post == null ? null : post.getSubreddit().getName(),
                    entry.getFaculty() == null ? null : entry.getFaculty().getCode(),
                    name(entry.getAccount()),
                    entry.getUntil());
        }

        private static String name(Account account) {
            return account == null ? null : account.isDeleted() ? "[deleted]" : account.getUsername();
        }
    }
}
