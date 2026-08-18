package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** One check on a template, e.g. "Front brake pads" under the "Brakes" section. */
@Entity
@Table(name = "inspection_template_items")
public class InspectionTemplateItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private InspectionTemplate template;

    /** Grouping heading shown on the job card, e.g. Brakes, Fluids, Tyres. */
    @Column(nullable = false)
    private String section;

    @Column(nullable = false)
    private String label;

    @Column(nullable = false)
    private int orderIndex;

    /** Optional part to suggest when this check fails, pre-pricing the remedy. */
    private Long suggestedSparePartId;

    /** Labour hours to quote when this check fails. */
    private BigDecimal suggestedLabourHours;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public InspectionTemplate getTemplate() {
        return template;
    }

    public void setTemplate(InspectionTemplate template) {
        this.template = template;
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
