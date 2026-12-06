package com.upbunify.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/** Una din cele 15 facultăți (seed în V6). Se citește doar; se va edita din panoul de admin (Faza 4). */
@Entity
@Table(name = "faculties")
@Getter
@NoArgsConstructor
public class Faculty {

    @Id
    private Short id;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = 10)
    private String slug;

    @Column(nullable = false, length = 100)
    private String name;

    // Lazy: contul își încarcă facultatea la fiecare cerere, dar domeniile trebuie doar la lista de facultăți.
    @ElementCollection
    @CollectionTable(name = "faculty_email_domains", joinColumns = @JoinColumn(name = "faculty_id"))
    @Column(name = "domain", length = 100)
    @OrderBy
    private List<String> domains = new ArrayList<>();

    public Faculty(Short id, String code, String slug, String name) {
        this.id = id;
        this.code = code;
        this.slug = slug;
        this.name = name;
    }
}
