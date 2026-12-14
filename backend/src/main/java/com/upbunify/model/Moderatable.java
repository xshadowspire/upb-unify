package com.upbunify.model;

import java.util.Objects;
import java.util.UUID;

/** Ce se poate raporta și modera: o postare sau un comentariu. */
public interface Moderatable {

    UUID getId();

    ContentStatus getStatus();

    void setStatus(ContentStatus status);

    Account getAuthor();

    boolean isDeleted();

    /** Comunitatea în care apare: moderatorii facultății ei îl pot ascunde, scoate și restaura. */
    Subreddit community();

    /** Nici ascuns, nici scos de moderatori (ștergerea de către autor se verifică separat, cu isDeleted). */
    default boolean isPublished() {
        return getStatus() == ContentStatus.PUBLISHED;
    }

    default boolean isAuthoredBy(Account account) {
        return getAuthor() != null && account != null && Objects.equals(getAuthor().getId(), account.getId());
    }
}
