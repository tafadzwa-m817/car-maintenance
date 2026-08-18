package zw.co.clins.repository;

import zw.co.clins.entity.Attachment;
import zw.co.clins.entity.AttachmentOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByOwnerTypeAndOwnerIdOrderByUploadedAtDesc(AttachmentOwnerType ownerType, Long ownerId);

    long countByOwnerTypeAndOwnerId(AttachmentOwnerType ownerType, Long ownerId);
}
