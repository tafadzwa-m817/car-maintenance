package zw.co.clins.dto;

import zw.co.clins.entity.InspectionTemplate;

import java.math.BigDecimal;
import java.util.List;

public record InspectionTemplateResponse(
        Long id,
        String name,
        String description,
        boolean active,
        List<Item> items) {

    public record Item(
            Long id,
            String section,
            String label,
            int orderIndex,
            Long suggestedSparePartId,
            BigDecimal suggestedLabourHours) {
    }

    public static InspectionTemplateResponse from(InspectionTemplate t) {
        return new InspectionTemplateResponse(t.getId(), t.getName(), t.getDescription(), t.isActive(),
                t.getItems().stream()
                        .map(i -> new Item(i.getId(), i.getSection(), i.getLabel(), i.getOrderIndex(),
                                i.getSuggestedSparePartId(), i.getSuggestedLabourHours()))
                        .toList());
    }
}
