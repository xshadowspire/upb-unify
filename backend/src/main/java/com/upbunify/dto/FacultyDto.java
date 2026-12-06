package com.upbunify.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.upbunify.model.Faculty;

import java.util.List;

/** {@code domains} apare doar în lista de facultăți (pagina de înregistrare); în profil e null și lipsește. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FacultyDto(String code, String slug, String name, List<String> domains) {

    public static FacultyDto withDomains(Faculty faculty) {
        return new FacultyDto(faculty.getCode(), faculty.getSlug(), faculty.getName(), List.copyOf(faculty.getDomains()));
    }

    public static FacultyDto of(Faculty faculty) {
        return faculty == null ? null : new FacultyDto(faculty.getCode(), faculty.getSlug(), faculty.getName(), null);
    }
}
