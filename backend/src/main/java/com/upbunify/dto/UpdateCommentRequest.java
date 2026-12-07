package com.upbunify.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCommentRequest(
        @NotBlank(message = "Comment content is required")
        // Plafon pentru cereri uriașe; cele 1000 de caractere le numără CommentService după formatare.
        // Un comentariu cu litere îngroșate are mai multe char-uri decât caractere și trebuie să poată fi editat.
        @Size(max = 2000, message = "Comment content is too long")
        String content
) {
}
