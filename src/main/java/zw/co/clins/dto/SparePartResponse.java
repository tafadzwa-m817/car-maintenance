package zw.co.clins.dto;

import zw.co.clins.entity.SparePart;

import java.math.BigDecimal;

public record SparePartResponse(
        Long id,
        String partNumber,
        String name,
        String category,
        String description,
        BigDecimal unitPrice,
        int quantityInStock,
        int reorderLevel,
        boolean belowReorder,
        String location,
        Long preferredSupplierId,
        Integer warrantyMonths) {

    public static SparePartResponse from(SparePart p) {
        return new SparePartResponse(p.getId(), p.getPartNumber(), p.getName(), p.getCategory(),
                p.getDescription(), p.getUnitPrice(), p.getQuantityInStock(), p.getReorderLevel(),
                p.isBelowReorder(), p.getLocation(), p.getPreferredSupplierId(),
                p.getWarrantyMonths());
    }
}
