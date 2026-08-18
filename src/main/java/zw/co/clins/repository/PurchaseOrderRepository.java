package zw.co.clins.repository;

import zw.co.clins.entity.PurchaseOrder;
import zw.co.clins.entity.PurchaseOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findByStatusOrderByCreatedAtDesc(PurchaseOrderStatus status);

    List<PurchaseOrder> findBySupplierIdOrderByCreatedAtDesc(Long supplierId);

    List<PurchaseOrder> findAllByOrderByCreatedAtDesc();
}
