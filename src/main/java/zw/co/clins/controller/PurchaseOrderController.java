package zw.co.clins.controller;

import zw.co.clins.dto.PurchaseOrderRequest;
import zw.co.clins.dto.PurchaseOrderResponse;
import zw.co.clins.dto.ReceiveGoodsRequest;
import zw.co.clins.entity.PurchaseOrderStatus;
import zw.co.clins.service.PurchaseOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/purchase-orders")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
@Tag(name = "Purchase Orders", description = "Ordering stock from suppliers and receiving it into inventory")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    public PurchaseOrderController(PurchaseOrderService purchaseOrderService) {
        this.purchaseOrderService = purchaseOrderService;
    }

    @GetMapping
    @Operation(summary = "List purchase orders, newest first")
    public List<PurchaseOrderResponse> list(@RequestParam(required = false) PurchaseOrderStatus status,
                                            @RequestParam(required = false) Long supplierId) {
        return purchaseOrderService.list(status, supplierId);
    }

    @GetMapping("/{id}")
    public PurchaseOrderResponse get(@PathVariable Long id) {
        return purchaseOrderService.get(id);
    }

    @PostMapping
    @Operation(summary = "Raise a draft purchase order")
    public ResponseEntity<PurchaseOrderResponse> create(@Valid @RequestBody PurchaseOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(purchaseOrderService.create(request));
    }

    @PostMapping("/from-reorder")
    @Operation(summary = "Draft an order covering this supplier's parts that are below their reorder level")
    public ResponseEntity<PurchaseOrderResponse> fromReorder(
            @RequestParam Long supplierId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expectedDate) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(purchaseOrderService.draftFromReorderList(supplierId, expectedDate));
    }

    @PutMapping("/{id}")
    public PurchaseOrderResponse update(@PathVariable Long id,
                                        @Valid @RequestBody PurchaseOrderRequest request) {
        return purchaseOrderService.update(id, request);
    }

    @PostMapping("/{id}/send")
    @Operation(summary = "Mark as sent and email the order to the supplier")
    public PurchaseOrderResponse send(@PathVariable Long id) {
        return purchaseOrderService.send(id);
    }

    @PostMapping("/{id}/receive")
    @Operation(summary = "Receive goods; each line posts a RECEIVE stock movement")
    public PurchaseOrderResponse receive(@PathVariable Long id,
                                         @Valid @RequestBody ReceiveGoodsRequest request) {
        return purchaseOrderService.receive(id, request);
    }

    @PostMapping("/{id}/cancel")
    public PurchaseOrderResponse cancel(@PathVariable Long id) {
        return purchaseOrderService.cancel(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        purchaseOrderService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
