package zw.co.clins.dto;

import zw.co.clins.entity.Attachment;
import zw.co.clins.entity.AttachmentOwnerType;

import java.time.Instant;

public record AttachmentResponse(
        Long id,
        AttachmentOwnerType ownerType,
        Long ownerId,
        String fileName,
        String contentType,
        long sizeBytes,
        boolean image,
        String caption,
        Long uploadedByUserId,
        String uploadedByUsername,
        Instant uploadedAt,
        String downloadUrl) {

    public static AttachmentResponse from(Attachment a) {
        return new AttachmentResponse(a.getId(), a.getOwnerType(), a.getOwnerId(), a.getFileName(),
                a.getContentType(), a.getSizeBytes(), a.isImage(), a.getCaption(),
                a.getUploadedByUserId(), a.getUploadedByUsername(), a.getUploadedAt(),
                "/api/attachments/" + a.getId() + "/download");
    }
}
