package com.upbunify.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdatePostRequest {

    // Doar plafon pentru cereri uriașe: limitele reale (3–150, 10000) le numără PostService în caractere.
    // @Size numără char-uri, iar o literă îngroșată salvată are două, deci un titlu formatat n-ar mai trece la editare.
    @Size(max = 300, message = "Title is too long")
    private String title;

    @Size(max = 20000, message = "Content is too long")
    private String content;
}
