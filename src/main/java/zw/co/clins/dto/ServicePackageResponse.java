package zw.co.clins.dto;

import zw.co.clins.entity.ServicePackage;

import java.math.BigDecimal;
import java.util.List;

public record ServicePackageResponse(
        Long id,
        String code,
        String name,
        String description,
        BigDecimal labourHours,
        BigDecimal fixedPrice,
        String appliesTo,
        boolean active,
        BigDecimal partsTotal,
        BigDecimal indicativePrice,
        List<Item> items) {

    public record Item(
            Long id,
            Long sparePartId,
            String partNumber,
            String partName,
            int quantity,
            BigDecimal unitPrice,
            int quantityInStock) {
    }

    /**
     * @param labourRate used to derive the indicative price when the package has
     *                   no fixed price of its own
     */
    public static ServicePackageResponse from(ServicePackage p, BigDecimal labourRate) {
        BigDecimal partsTotal = p.getPartsTotal();
        BigDecimal indicative = p.getFixedPrice() != null
                ? p.getFixedPrice()
                : partsTotal.add(p.getLabourHours().multiply(labourRate));

        return new ServicePackageResponse(
                p.getId(), p.getCode(), p.getName(), p.getDescription(), p.getLabourHours(),
                p.getFixedPrice(), p.getAppliesTo(), p.isActive(), partsTotal, indicative,
                p.getItems().stream()
                        .map(i -> new Item(i.getId(), i.getSparePart().getId(),
                                i.getSparePart().getPartNumber(), i.getSparePart().getName(),
                                i.getQuantity(), i.getSparePart().getUnitPrice(),
                                i.getSparePart().getQuantityInStock()))
                        .toList());
    }
}
