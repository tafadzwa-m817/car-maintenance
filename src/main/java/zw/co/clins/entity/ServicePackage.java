package zw.co.clins.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * A named piece of work — "Major service, 2.0 litre" — bundling labour hours with
 * a bill of parts. Turns quoting and job setup from freehand typing into one
 * choice, and keeps pricing consistent between technicians.
 */
@Entity
@Table(name = "service_packages")
public class ServicePackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private BigDecimal labourHours = BigDecimal.ZERO;

    /**
     * A flat price for the whole package. When null the package is priced from
     * labour at the standard rate plus the parts at their unit price.
     */
    private BigDecimal fixedPrice;

    /** Applicability hint shown when choosing, e.g. "Petrol, up to 2.0L". */
    private String appliesTo;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "servicePackage", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ServicePackageItem> items = new ArrayList<>();

    public void addItem(ServicePackageItem item) {
        item.setServicePackage(this);
        items.add(item);
    }

    /** Parts total at current unit prices. */
    public BigDecimal getPartsTotal() {
        return items.stream()
                .map(i -> i.getSparePart().getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getLabourHours() {
        return labourHours;
    }

    public void setLabourHours(BigDecimal labourHours) {
        this.labourHours = labourHours;
    }

    public BigDecimal getFixedPrice() {
        return fixedPrice;
    }

    public void setFixedPrice(BigDecimal fixedPrice) {
        this.fixedPrice = fixedPrice;
    }

    public String getAppliesTo() {
        return appliesTo;
    }

    public void setAppliesTo(String appliesTo) {
        this.appliesTo = appliesTo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<ServicePackageItem> getItems() {
        return items;
    }

    public void setItems(List<ServicePackageItem> items) {
        this.items = items;
    }
}
