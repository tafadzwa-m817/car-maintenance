package zw.co.clins.dto;

import zw.co.clins.entity.Inspection;
import zw.co.clins.entity.InspectionOutcome;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InspectionResponse(
        Long id,
        Long workOrderId,
        Long templateId,
        String templateName,
        Inspection.Status status,
        Long performedByUserId,
        String performedByName,
        Integer mileage,
        String summary,
        long passCount,
        long attentionCount,
        long failCount,
        List<Result> results,
        Instant createdAt,
        Instant completedAt) {

    public record Result(
            Long id,
            String section,
            String label,
            int orderIndex,
            InspectionOutcome outcome,
            String note,
            String recommendedAction,
            Long suggestedSparePartId,
            BigDecimal suggestedLabourHours,
            boolean advisory) {
    }

    public static InspectionResponse from(Inspection i) {
        return new InspectionResponse(
                i.getId(), i.getWorkOrderId(), i.getTemplateId(), i.getTemplateName(), i.getStatus(),
                i.getPerformedByUserId(), i.getPerformedByName(), i.getMileage(), i.getSummary(),
                i.countByOutcome(InspectionOutcome.PASS),
                i.countByOutcome(InspectionOutcome.ATTENTION),
                i.countByOutcome(InspectionOutcome.FAIL),
                i.getResults().stream()
                        .map(r -> new Result(r.getId(), r.getSection(), r.getLabel(), r.getOrderIndex(),
                                r.getOutcome(), r.getNote(), r.getRecommendedAction(),
                                r.getSuggestedSparePartId(), r.getSuggestedLabourHours(), r.isAdvisory()))
                        .toList(),
                i.getCreatedAt(), i.getCompletedAt());
    }
}
