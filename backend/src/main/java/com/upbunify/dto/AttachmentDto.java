package com.upbunify.dto;

import com.upbunify.model.Attachment;

import java.util.UUID;

/** Un fișier, cum îl vede pagina: numele original, mărimea și tipul. Descărcarea e la /attachments/{id}/download. */
public record AttachmentDto(UUID id, String name, long size, String mimeType) {

    public static AttachmentDto of(Attachment attachment) {
        return new AttachmentDto(attachment.getId(), attachment.getOriginalName(), attachment.getSizeBytes(),
                attachment.getMimeType());
    }
}
