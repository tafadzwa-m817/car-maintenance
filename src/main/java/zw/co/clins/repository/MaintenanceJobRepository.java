package zw.co.clins.repository;

import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface MaintenanceJobRepository extends JpaRepository<MaintenanceJob, Long> {

    List<MaintenanceJob> findByVehicleOwnerId(Long ownerId);

    List<MaintenanceJob> findByMechanicId(Long mechanicId);

    List<MaintenanceJob> findByVehicleIdOrderByCreatedAtDesc(Long vehicleId);

    List<MaintenanceJob> findByEquipmentIdOrderByCreatedAtDesc(Long equipmentId);

    /** Completed jobs whose labour warranty has not yet lapsed. */
    List<MaintenanceJob> findByWarrantyUntilDateGreaterThanEqualOrderByWarrantyUntilDateAsc(LocalDate date);

    /**
     * Faceted search over work orders, newest first. Every filter is optional; the
     * ownerId facet is what scopes a customer to their own vehicles' jobs.
     */
    @Query("""
            select j from MaintenanceJob j
            where (:status is null or j.status = :status)
              and (:mechanicId is null or j.mechanic.id = :mechanicId)
              and (:vehicleId is null or j.vehicle.id = :vehicleId)
              and (:ownerId is null or j.vehicle.owner.id = :ownerId)
              and (:branchId is null or j.branchId = :branchId)
              and (:q is null
                   or lower(j.description) like lower(concat('%', :q, '%'))
                   or lower(coalesce(j.workNotes, '')) like lower(concat('%', :q, '%')))
            order by j.createdAt desc
            """)
    Page<MaintenanceJob> search(@Param("status") JobStatus status,
                                @Param("mechanicId") Long mechanicId,
                                @Param("vehicleId") Long vehicleId,
                                @Param("ownerId") Long ownerId,
                                @Param("branchId") Long branchId,
                                @Param("q") String q,
                                Pageable pageable);
}
