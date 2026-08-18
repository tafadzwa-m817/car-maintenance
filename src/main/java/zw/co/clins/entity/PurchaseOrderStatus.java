package zw.co.clins.entity;

/**
 * Lifecycle of a purchase order:
 * DRAFT -> SENT -> PARTIALLY_RECEIVED -> RECEIVED, or CANCELLED from DRAFT/SENT.
 */
public enum PurchaseOrderStatus {
    DRAFT,
    SENT,
    PARTIALLY_RECEIVED,
    RECEIVED,
    CANCELLED
}
