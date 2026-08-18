package zw.co.clins.repository;

import zw.co.clins.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, Long entityId);

    /**
     * Faceted search over the trail. Parameters are named {@code fromTime}/{@code toTime}
     * rather than from/to, which read as HQL keywords.
     */
    @Query("""
            select a from AuditLog a
            where (:entityType is null or a.entityType = :entityType)
              and (:actorUserId is null or a.actorUserId = :actorUserId)
              and (:action is null or a.action = :action)
              and (:fromTime is null or a.createdAt >= :fromTime)
              and (:toTime is null or a.createdAt <= :toTime)
            order by a.createdAt desc
            """)
    Page<AuditLog> search(@Param("entityType") String entityType,
                          @Param("actorUserId") Long actorUserId,
                          @Param("action") String action,
                          @Param("fromTime") Instant fromTime,
                          @Param("toTime") Instant toTime,
                          Pageable pageable);
}
