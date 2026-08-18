package zw.co.clins;

import zw.co.clins.dto.PurchaseOrderRequest;
import zw.co.clins.dto.PurchaseOrderResponse;
import zw.co.clins.dto.ReceiveGoodsRequest;
import zw.co.clins.entity.InventoryTransaction;
import zw.co.clins.entity.PurchaseOrderStatus;
import zw.co.clins.entity.SparePart;
import zw.co.clins.entity.Supplier;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.repository.InventoryTransactionRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.repository.SupplierRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.service.PurchaseOrderService;
import zw.co.clins.support.TestAuth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Receiving goods is the one path by which stock enters the workshop from
 * outside, and it must land in the inventory ledger like every other movement.
 */
@SpringBootTest
@ActiveProfiles("test")
class PurchaseOrderFlowTest {

    @Autowired
    private PurchaseOrderService purchaseOrderService;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private SparePartRepository sparePartRepository;

    @Autowired
    private InventoryTransactionRepository transactionRepository;

    @Autowired
    private UserRepository userRepository;

    private Supplier supplier;
    private SparePart part;

    @BeforeEach
    void setUp() {
        TestAuth.as(userRepository, "manager");

        supplier = supplierRepository.findByActiveTrueOrderByNameAsc().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Seeded supplier missing"));

        part = new SparePart();
        part.setPartNumber("TEST-" + System.nanoTime());
        part.setName("Test widget");
        part.setUnitPrice(new BigDecimal("10.00"));
        part.setQuantityInStock(0);
        part.setReorderLevel(4);
        part.setPreferredSupplierId(supplier.getId());
        part = sparePartRepository.save(part);
    }

    @AfterEach
    void tearDown() {
        TestAuth.clear();
    }

    private PurchaseOrderResponse draftFor(int quantity) {
        return purchaseOrderService.create(new PurchaseOrderRequest(
                supplier.getId(), null, "Test order",
                List.of(new PurchaseOrderRequest.Line(part.getId(), quantity, new BigDecimal("8.00")))));
    }

    @Test
    @DisplayName("a new order is a draft with a generated reference and a costed total")
    void createDraft() {
        PurchaseOrderResponse po = draftFor(10);

        assertThat(po.status()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(po.reference()).startsWith("PO-");
        assertThat(po.total()).isEqualByComparingTo("80.00");
        assertThat(po.lines()).hasSize(1);
        assertThat(po.lines().get(0).quantityOutstanding()).isEqualTo(10);
    }

    @Test
    @DisplayName("goods cannot be received against a draft")
    void cannotReceiveADraft() {
        PurchaseOrderResponse po = draftFor(10);
        Long lineId = po.lines().get(0).id();

        assertThatThrownBy(() -> purchaseOrderService.receive(po.id(),
                new ReceiveGoodsRequest(List.of(new ReceiveGoodsRequest.Line(lineId, 5)), null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Send the purchase order");
    }

    @Test
    @DisplayName("receiving raises stock and writes a RECEIVE transaction")
    void receivingUpdatesStockAndLedger() {
        PurchaseOrderResponse po = purchaseOrderService.send(draftFor(10).id());
        Long lineId = po.lines().get(0).id();

        PurchaseOrderResponse afterPartial = purchaseOrderService.receive(po.id(),
                new ReceiveGoodsRequest(List.of(new ReceiveGoodsRequest.Line(lineId, 4)), "GRN-1"));

        assertThat(afterPartial.status()).isEqualTo(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        assertThat(sparePartRepository.findById(part.getId()).orElseThrow().getQuantityInStock())
                .isEqualTo(4);

        List<InventoryTransaction> movements =
                transactionRepository.findBySparePartIdOrderByCreatedAtDesc(part.getId());
        assertThat(movements).hasSize(1);
        assertThat(movements.get(0).getType()).isEqualTo(InventoryTransaction.Type.RECEIVE);
        assertThat(movements.get(0).getQuantityChange()).isEqualTo(4);
        assertThat(movements.get(0).getReason()).contains("GRN-1");

        PurchaseOrderResponse afterRest = purchaseOrderService.receive(po.id(),
                new ReceiveGoodsRequest(List.of(new ReceiveGoodsRequest.Line(lineId, 6)), null));

        assertThat(afterRest.status()).isEqualTo(PurchaseOrderStatus.RECEIVED);
        assertThat(afterRest.receivedAt()).isNotNull();
        assertThat(sparePartRepository.findById(part.getId()).orElseThrow().getQuantityInStock())
                .isEqualTo(10);
    }

    @Test
    @DisplayName("receiving more than was ordered is refused")
    void cannotOverReceive() {
        PurchaseOrderResponse po = purchaseOrderService.send(draftFor(3).id());
        Long lineId = po.lines().get(0).id();

        assertThatThrownBy(() -> purchaseOrderService.receive(po.id(),
                new ReceiveGoodsRequest(List.of(new ReceiveGoodsRequest.Line(lineId, 4)), null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 3 outstanding");
    }

    @Test
    @DisplayName("the reorder list drafts an order for the preferred supplier's low parts")
    void draftFromReorderList() {
        // The seeded part sits below its reorder level and names this supplier.
        PurchaseOrderResponse po = purchaseOrderService.draftFromReorderList(supplier.getId(), null);

        assertThat(po.status()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(po.lines()).isNotEmpty();
        assertThat(po.lines()).allSatisfy(line -> assertThat(line.quantityOrdered()).isPositive());
    }
}
