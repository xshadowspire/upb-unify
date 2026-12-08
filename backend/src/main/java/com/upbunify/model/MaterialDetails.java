package com.upbunify.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Materia, anul, semestrul și felul unui material (V12). Îl are doar o postare MATERIAL; API-ul îl dă la fel. */
@Embeddable
public record MaterialDetails(
        @Column(name = "material_course", length = 100) String courseName,
        @Column(name = "material_year") Short studyYear,
        @Column(name = "material_semester") Short semester,
        @Enumerated(EnumType.STRING) @Column(name = "material_kind", length = 10) MaterialKind kind
) {}
