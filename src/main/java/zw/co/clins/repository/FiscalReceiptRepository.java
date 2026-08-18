package zw.co.clins.repository;

import zw.co.clins.entity.FiscalReceipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FiscalReceiptRepository extends JpaRepository<FiscalReceipt, Long> {

    Optional<FiscalReceipt> findFirstByInvoiceIdOrderByIdDesc(Long invoiceId);

    List<FiscalReceipt> findByStatusOrderByCreatedAtAsc(FiscalReceipt.Status status);

    List<FiscalReceipt> findAllByOrderByCreatedAtDesc();
}
