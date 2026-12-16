package com.upbunify.model;

/** Tipurile de notificări (userflow §7); cele de moderare și suspendare vin cu blocurile lor din Faza 4. */
public enum NotificationType {
    POST_COMMENT,
    COMMENT_REPLY,
    NEW_ANNOUNCEMENT,
    MOD_APPOINTED,
    /** Un moderator (sau ascunderea automată, după rapoarte) a ascuns, scos sau restaurat conținutul autorului. */
    CONTENT_MODERATED,
    /** Un moderator a închis raportul: raportorul află doar că s-a uitat cineva, nu ce a decis. */
    REPORT_RESOLVED,
    /** Adminul a suspendat contul: motivul și data de sfârșit vin din acțiunea din jurnal. */
    ACCOUNT_SUSPENDED
}
