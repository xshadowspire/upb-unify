package com.upbunify.model;

/** Starea unei postări sau a unui comentariu (userflow §11.2). Ștergerea de către autor rămâne deletedAt. */
public enum ContentStatus {
    PUBLISHED,
    /** Ascuns până se uită un moderator: îl văd doar autorul și moderatorii facultății. Se poate restaura. */
    HIDDEN,
    /** Scos de un moderator, cu motiv: apare ca [removed] pentru toți și nu se mai restaurează. */
    REMOVED
}
