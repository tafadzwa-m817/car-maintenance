package zw.co.clins.service;

import zw.co.clins.dto.GpsPingRequest;
import zw.co.clins.entity.GpsPing;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.GpsPingRepository;
import zw.co.clins.repository.VehicleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class GpsTrackingService {

    private final GpsPingRepository pingRepository;
    private final VehicleRepository vehicleRepository;

    public GpsTrackingService(GpsPingRepository pingRepository,
                              VehicleRepository vehicleRepository) {
        this.pingRepository = pingRepository;
        this.vehicleRepository = vehicleRepository;
    }

    /** Ingest a position report from a device. */
    @Transactional
    public GpsPing ingest(GpsPingRequest request) {
        if (!vehicleRepository.existsById(request.vehicleId())) {
            throw new ResourceNotFoundException("Vehicle not found: " + request.vehicleId());
        }
        GpsPing ping = new GpsPing();
        ping.setVehicleId(request.vehicleId());
        ping.setLatitude(request.latitude());
        ping.setLongitude(request.longitude());
        ping.setSpeedKph(request.speedKph());
        ping.setHeading(request.heading());
        ping.setDeviceId(request.deviceId());
        ping.setRecordedAt(request.recordedAt() != null ? request.recordedAt() : Instant.now());
        return pingRepository.save(ping);
    }

    @Transactional(readOnly = true)
    public GpsPing latest(Long vehicleId) {
        return pingRepository.findFirstByVehicleIdOrderByRecordedAtDesc(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No position reports for vehicle " + vehicleId));
    }

    @Transactional(readOnly = true)
    public List<GpsPing> history(Long vehicleId, int limit) {
        return pingRepository.findByVehicleIdOrderByRecordedAtDesc(vehicleId, PageRequest.of(0, limit));
    }

    /** Last known position for every vehicle that has ever reported. */
    @Transactional(readOnly = true)
    public List<GpsPing> latestForAllVehicles() {
        List<GpsPing> result = new ArrayList<>();
        vehicleRepository.findAll().forEach(v ->
                pingRepository.findFirstByVehicleIdOrderByRecordedAtDesc(v.getId())
                        .ifPresent(result::add));
        return result;
    }
}
