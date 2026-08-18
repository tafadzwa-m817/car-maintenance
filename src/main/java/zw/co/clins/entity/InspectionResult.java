package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * One completed check. The label and section are copied from the template rather
 * than referenced, so a job card stays a faithful record of what was inspected
 * even after the template changes.
 */
@Entity
@Table(name = "inspection_results")
public class InspectionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private Inspection inspection;

    @Column(nullable = false)
    private String section;

    @Column(nullable = false)
    private String label;

    @Column(nullable = false)
    private int orderIndex;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InspectionOutcome outcome = InspectionOutcome.NOT_APPLICABLE;

    @Column(length = 1000)
    private String note;

    /** What the customer should be quoted if this is not a pass. */
    private String recommendedAction;

    private Long suggestedSparePartId;

    private BigDecimal suggestedLabourHours;

    /** True for anything worth quoting back to the customer. */
    public boolean isAdvisory() {
        return outcome == InspectionOutcome.ATTENTION || outcome == InspectionOutcome.FAIL;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Inspection getInspection() {
        return inspection;
    }

    public void setInspection(Inspection inspection) {
        this.inspection = inspection;
    }

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public int getOrderIndex() {
        return orderIndex;
    }

    public void setOrderIndex(int orderIndex) {
        this.orderIndex = orderIndex;
    }

    public InspectionOutcome getOutcome() {
        return outcome;
    }

    public void setOutcome(InspectionOutcome outcome) {
        this.outcome = outcome;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getRecommendedAction() {
        return recommendedAction;
    }

    public void setRecommendedAction(String recommendedAction) {
        this.recommendedAction = recommendedAction;
    }

    public Long getSuggestedSparePartId() {
        return suggestedSparePartId;
    }

    public void setSuggestedSparePartId(Long suggestedSparePartId) {
        this.suggestedSparePartId = suggestedSparePartId;
    }

    public BigDecimal getSuggestedLabourHours() {
        return suggestedLabourHours;
    }

    public void setSuggestedLabourHours(BigDecimal suggestedLabourHours) {
        this.suggestedLabourHours = suggestedLabourHours;
    }
}
