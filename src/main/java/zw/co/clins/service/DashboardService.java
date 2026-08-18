package zw.co.clins.service;

import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Role;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregate read models backing the Home, Dashboard and Income Dashboard screens.
 * Home is role-aware; the main dashboard and income views are staff-facing.
 */
@Service
public class DashboardService {

    private final MaintenanceJobRepository jobRepository;
    private final VehicleRepository vehicleRepository;
    private final SparePartRepository sparePartRepository;
    private final NotificationService notificationService;
    private final ReportService reportService;
    private final PredictiveMaintenanceService predictiveService;

    public DashboardService(MaintenanceJobRepository jobRepository,
                            VehicleRepository vehicleRepository,
                            SparePartRepository sparePartRepository,
                            NotificationService notificationService,
                            ReportService reportService,
                            PredictiveMaintenanceService predictiveService) {
        this.jobRepository = jobRepository;
        this.vehicleRepository = vehicleRepository;
        this.sparePartRepository = sparePartRepository;
        this.notificationService = notificationService;
        this.reportService = reportService;
        this.predictiveService = predictiveService;
    }

    private static boolean isOpen(MaintenanceJob j) {
        return j.getStatus() != JobStatus.COMPLETED && j.getStatus() != JobStatus.CANCELLED;
    }

    /** A compact, role-aware landing summary for the current user. */
    @Transactional(readOnly = true)
    public Map<String, Object> home() {
        Map<String, Object> home = new LinkedHashMap<>();
        home.put("unreadNotifications", notificationService.unreadCount());

        if (SecurityUtils.isStaffOverseer()) {
            List<MaintenanceJob> all = jobRepository.findAll();
            home.put("scope", "STAFF");
            home.put("openWorkOrders", all.stream().filter(DashboardService::isOpen).count());
            home.put("totalVehicles", vehicleRepository.count());
            home.put("partsBelowReorder", sparePartRepository.findBelowReorderLevel().size());
            home.put("predictiveAlerts", predictiveService.alerts().size());
        } else if (SecurityUtils.hasRole(Role.MECHANIC)) {
            List<MaintenanceJob> mine = jobRepository.findByMechanicId(SecurityUtils.currentUserId());
            home.put("scope", "MECHANIC");
            home.put("assignedOpen", mine.stream().filter(DashboardService::isOpen).count());
            home.put("inProgress", mine.stream()
                    .filter(j -> j.getStatus() == JobStatus.IN_PROGRESS).count());
        } else {
            List<MaintenanceJob> mine = jobRepository.findByVehicleOwnerId(SecurityUtils.currentUserId());
            home.put("scope", "CUSTOMER");
            home.put("myVehicles", vehicleRepository.findByOwnerId(SecurityUtils.currentUserId()).size());
            home.put("myOpenWorkOrders", mine.stream().filter(DashboardService::isOpen).count());
        }
        return home;
    }

    /** Staff operational dashboard: work-order mix, revenue and stock health. */
    @Transactional(readOnly = true)
    public Map<String, Object> operational() {
        Map<String, Object> dash = new LinkedHashMap<>();
        dash.put("workOrders", reportService.workOrderSummary());
        dash.put("revenue", reportService.revenueSummary());
        dash.put("partsBelowReorder", sparePartRepository.findBelowReorderLevel().size());
        dash.put("predictiveAlerts", predictiveService.alerts().size());
        return dash;
    }

    /** Income dashboard: the revenue view. */
    @Transactional(readOnly = true)
    public Map<String, Object> income() {
        return reportService.revenueSummary();
    }
}
