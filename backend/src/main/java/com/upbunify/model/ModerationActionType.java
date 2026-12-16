package com.upbunify.model;

/** Ce a făcut un moderator (sau ascunderea automată); suspendările și numirile vin cu blocul 4. */
public enum ModerationActionType {
    HIDE,
    REMOVE,
    RESTORE,
    /** „Păstrează” din coadă: rapoartele se resping, conținutul rămâne cum e și autorul nu e notificat. */
    DISMISS,
    /** Ale adminului, pe un cont (blocul 4); apar doar în Audit, nu și în jurnalul /mod al facultății. */
    SUSPEND,
    UNSUSPEND,
    APPOINT_MOD,
    REVOKE_MOD
}
