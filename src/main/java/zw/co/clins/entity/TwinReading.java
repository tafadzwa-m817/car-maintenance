package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A telemetry reading feeding an asset's digital twin, e.g. engine_temp=92 C or
 * oil_pressure=40 psi. The twin's current state is the latest reading per metric.
 */
@Entity
@Table(name = "twin_readings")
public class TwinReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** VEHICLE or EQUIPMENT. */
    @Column(nullable = false)
    private String assetType;

    @Column(nullable = false)
    private Long assetId;

    @Column(nullable = false)
    private String metric;

    @Column(name = "reading_value", nullable = false)
    private double value;

    private String unit;

    @Column(nullable = false)
    private Instant recordedAt = Instant.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAssetType() {
        return assetType;
    }

    public void setAssetType(String assetType) {
        this.assetType = assetType;
    }

    public Long getAssetId() {
        return assetId;
    }

    public void setAssetId(Long assetId) {
        this.assetId = assetId;
    }

    public String getMetric() {
        return metric;
    }

    public void setMetric(String metric) {
        this.metric = metric;
    }

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public void setRecordedAt(Instant recordedAt) {
        this.recordedAt = recordedAt;
    }
}
