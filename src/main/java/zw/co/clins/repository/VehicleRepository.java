package zw.co.clins.repository;

import zw.co.clins.entity.Vehicle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findByOwnerId(Long ownerId);

    /**
     * Free-text search across plate, VIN, make and model, optionally narrowed to
     * one owner. The ownerId facet is how a customer is kept to their own fleet.
     */
    @Query("""
            select v from Vehicle v
            where (:ownerId is null or v.owner.id = :ownerId)
              and (:q is null
                   or lower(v.licensePlate) like lower(concat('%', :q, '%'))
                   or lower(coalesce(v.vin, '')) like lower(concat('%', :q, '%'))
                   or lower(v.make) like lower(concat('%', :q, '%'))
                   or lower(v.model) like lower(concat('%', :q, '%')))
            order by v.id desc
            """)
    Page<Vehicle> search(@Param("ownerId") Long ownerId,
                         @Param("q") String q,
                         Pageable pageable);
}
