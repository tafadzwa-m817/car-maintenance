package zw.co.clins.repository;

import zw.co.clins.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByInvoiceIdOrderByReceivedAtDesc(Long invoiceId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.invoiceId = :invoiceId")
    BigDecimal sumForInvoice(@Param("invoiceId") Long invoiceId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p")
    BigDecimal sumAll();

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.receivedAt >= :from and p.receivedAt < :to")
    BigDecimal sumBetween(@Param("from") Instant from, @Param("to") Instant to);

    List<Payment> findByReceivedAtBetweenOrderByReceivedAtDesc(Instant from, Instant to);
}
