package zw.co.clins.repository;

import zw.co.clins.entity.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findByCustomerUserId(Long customerUserId);

    List<Invoice> findByStatus(Invoice.Status status);

    List<Invoice> findByStatusIn(Collection<Invoice.Status> statuses);

    /** Unsettled invoices whose due date has passed — drives the overdue reminder. */
    List<Invoice> findByStatusInAndDueDateBefore(Collection<Invoice.Status> statuses, LocalDate date);

    @Query("""
            select i from Invoice i
            where (:customerUserId is null or i.customerUserId = :customerUserId)
              and (:status is null or i.status = :status)
              and (:workOrderId is null or i.workOrderId = :workOrderId)
            order by i.issuedAt desc
            """)
    Page<Invoice> search(@Param("customerUserId") Long customerUserId,
                         @Param("status") Invoice.Status status,
                         @Param("workOrderId") Long workOrderId,
                         Pageable pageable);
}
