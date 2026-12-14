package com.upbunify.dto;

import com.upbunify.model.ContentStatus;
import com.upbunify.model.MaterialDetails;
import com.upbunify.model.PostType;

import java.util.List;
import java.util.UUID;

public class PostDto {

    public record PostResponse(
            UUID id,
            String title,
            String content,
            String imageUrl,
            Integer filter,
            String author,
            String community,
            long upvotes,
            long downvotes,
            long score,
            long commentCount,
            String userVote,
            String createdAt,
            String updatedAt,
            boolean deleted,
            // Codul facultății comunității (ACS); null = deschisă tuturor. Frontend-ul arată după el butoanele.
            String faculty,
            PostType type,
            boolean pinned,
            // Doar la MATERIAL: { courseName, studyYear, semester, kind }.
            MaterialDetails material,
            // Fișierele unui material, în ordinea urcării; gol la celelalte și la o postare ștearsă.
            List<AttachmentDto> attachments,
            // Ce vede cel care cere: HIDDEN doar autorul și moderatorii (cu banner); ceilalți văd REMOVED și [removed].
            ContentStatus status
    ) {}
}
