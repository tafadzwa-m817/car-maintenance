package zw.co.clins.controller;

import zw.co.clins.dto.AttachmentResponse;
import zw.co.clins.entity.Attachment;
import zw.co.clins.entity.AttachmentOwnerType;
import zw.co.clins.service.AttachmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/attachments")
@Tag(name = "Attachments", description = "Photos and documents attached to work orders, assets and billing")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @GetMapping
    @Operation(summary = "List the files attached to one record")
    public List<AttachmentResponse> list(@RequestParam AttachmentOwnerType ownerType,
                                         @RequestParam Long ownerId) {
        return attachmentService.list(ownerType, ownerId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a file against a record")
    public ResponseEntity<AttachmentResponse> upload(
            @RequestParam AttachmentOwnerType ownerType,
            @RequestParam Long ownerId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String caption) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attachmentService.upload(ownerType, ownerId, file, caption));
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Download the stored bytes")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        Attachment attachment = attachmentService.getForDownload(id);
        byte[] bytes = attachmentService.readBytes(attachment);

        MediaType type = attachment.getContentType() != null
                ? MediaType.parseMediaType(attachment.getContentType())
                : MediaType.APPLICATION_OCTET_STREAM;

        // Images render inline so the UI can preview them; everything else downloads.
        ContentDisposition disposition = ContentDisposition
                .builder(attachment.isImage() ? "inline" : "attachment")
                .filename(attachment.getFileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(bytes);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an attachment (uploader, or ADMIN/MANAGER)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        attachmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
