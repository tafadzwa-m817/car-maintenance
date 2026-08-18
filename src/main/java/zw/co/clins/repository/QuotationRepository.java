package zw.co.clins.repository;

import zw.co.clins.entity.Quotation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuotationRepository extends JpaRepository<Quotation, Long> {
    List<Quotation> findByCustomerUserId(Long customerUserId);
}
