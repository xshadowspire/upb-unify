package com.upbunify.model;

/** Ce a făcut un moderator (sau ascunderea automată); suspendările și numirile vin cu blocul 4. */
public enum ModerationActionType {
    HIDE,
    REMOVE,
    RESTORE,
    /** „Păstrează” din coadă: rapoartele se resping, conținutul rămâne cum e și autorul nu e notificat. */
    DISMISS
}
