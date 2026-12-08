package com.upbunify.model;

import java.util.Set;

/** Tipul unei comunități (V11). FACULTY e cea principală a facultății, GENERAL una deschisă tuturor (fără facultate). */
public enum CommunityKind {
    FACULTY, YEAR, COURSE, CLUB, GENERAL;

    /** Ce poate alege un student când face o comunitate sub facultatea lui. */
    public static final Set<CommunityKind> STUDENT_KINDS = Set.of(YEAR, COURSE, CLUB);
}
