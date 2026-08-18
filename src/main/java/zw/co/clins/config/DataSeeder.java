package zw.co.clins.config;

import zw.co.clins.entity.Branch;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.InspectionTemplate;
import zw.co.clins.entity.InspectionTemplateItem;
import zw.co.clins.entity.ServicePackage;
import zw.co.clins.entity.ServicePackageItem;
import zw.co.clins.entity.SparePart;
import zw.co.clins.entity.Supplier;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.repository.BranchRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.InspectionTemplateRepository;
import zw.co.clins.repository.ServicePackageRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.repository.SupplierRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Set;

/**
 * Seeds a demo account per role plus a sample branch, supplier, parts, vehicle
 * and job so the running app is immediately explorable. Skipped entirely once any
 * user exists, so it is a no-op against a persistent database.
 *
 * <p>There is no built-in password. Unless {@code app.seed.password} is set, a
 * fresh random one is generated on each boot and printed to the console once — a
 * deployment can never inherit a well-known credential from the source — and the
 * seeded accounts are flagged to require their own password at first sign-in.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;
    private final MaintenanceJobRepository jobRepository;
    private final BranchRepository branchRepository;
    private final SupplierRepository supplierRepository;
    private final SparePartRepository sparePartRepository;
    private final InspectionTemplateRepository inspectionTemplateRepository;
    private final ServicePackageRepository servicePackageRepository;
    private final PasswordEncoder passwordEncoder;
    private final String configuredPassword;
    private final boolean mustChangePassword;

    /** The password the demo accounts get, decided once per boot. */
    private String seedPassword;

    public DataSeeder(UserRepository userRepository,
                      VehicleRepository vehicleRepository,
                      MaintenanceJobRepository jobRepository,
                      BranchRepository branchRepository,
                      SupplierRepository supplierRepository,
                      SparePartRepository sparePartRepository,
                      InspectionTemplateRepository inspectionTemplateRepository,
                      ServicePackageRepository servicePackageRepository,
                      PasswordEncoder passwordEncoder,
                      @Value("${app.seed.password:}") String configuredPassword,
                      @Value("${app.seed.must-change-password:true}") boolean mustChangePassword) {
        this.userRepository = userRepository;
        this.vehicleRepository = vehicleRepository;
        this.jobRepository = jobRepository;
        this.branchRepository = branchRepository;
        this.supplierRepository = supplierRepository;
        this.sparePartRepository = sparePartRepository;
        this.inspectionTemplateRepository = inspectionTemplateRepository;
        this.servicePackageRepository = servicePackageRepository;
        this.passwordEncoder = passwordEncoder;
        this.configuredPassword = configuredPassword;
        this.mustChangePassword = mustChangePassword;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        boolean generated = configuredPassword == null || configuredPassword.isBlank();
        seedPassword = generated ? randomPassword() : configuredPassword;

        Branch main = new Branch();
        main.setName("Main Workshop");
        main.setCode("HRE");
        main.setAddress("Harare, Zimbabwe");
        branchRepository.save(main);

        User admin = createUser("admin", "admin@clins.co.zw", "System Admin", Role.ADMIN, main.getId());
        User manager = createUser("manager", "manager@clins.co.zw", "Mary Manager", Role.MANAGER, main.getId());
        User mechanic = createUser("mechanic", "mechanic@clins.co.zw", "Mike Mechanic", Role.MECHANIC, main.getId());
        User customer = createUser("customer", "customer@clins.co.zw", "Chris Customer", Role.CUSTOMER, null);

        main.setManagerUserId(manager.getId());
        branchRepository.save(main);

        Supplier supplier = new Supplier();
        supplier.setName("Zim Auto Spares");
        supplier.setContactName("Tendai Moyo");
        supplier.setEmail("orders@zimautospares.example");
        supplier.setPhone("+263 4 555 0100");
        supplier.setPaymentTerms("30 days net");
        supplier.setLeadTimeDays(5);
        supplierRepository.save(supplier);

        // One part deliberately sits below its reorder level so the purchasing
        // and predictive screens have something to show on first run.
        SparePart oil = seedPart("OIL-5W30-5L", "Engine oil 5W-30 (5L)", "Fluids",
                new BigDecimal("42.00"), 12, 5, supplier.getId(), 6);
        SparePart filter = seedPart("FLT-OIL-COR", "Oil filter — Corolla", "Filters",
                new BigDecimal("12.50"), 2, 6, supplier.getId(), 12);
        SparePart brakePads = seedPart("BRK-PAD-FR", "Brake pads — front set", "Brakes",
                new BigDecimal("68.00"), 8, 4, supplier.getId(), 12);

        seedInspectionTemplate(brakePads);
        seedServicePackage(oil, filter);

        Vehicle vehicle = new Vehicle();
        vehicle.setMake("Toyota");
        vehicle.setModel("Corolla");
        vehicle.setYear(2018);
        vehicle.setLicensePlate("ABC-1234");
        vehicle.setVin("JT2BF22K1W0123456");
        vehicle.setMileage(87000);
        vehicle.setOwner(customer);
        vehicleRepository.save(vehicle);

        MaintenanceJob job = new MaintenanceJob();
        job.setVehicle(vehicle);
        job.setDescription("Engine making a knocking sound at idle; please inspect.");
        job.setStatus(JobStatus.ASSIGNED);
        job.setMechanic(mechanic);
        job.setBranchId(main.getId());
        job.setDueDate(LocalDate.now().plusDays(3));
        jobRepository.save(job);

        log.info("Seeded demo users: {} / {} / {} / {}",
                admin.getUsername(), manager.getUsername(), mechanic.getUsername(), customer.getUsername());

        if (generated) {
            announceGeneratedPassword();
        }
    }

    /**
     * Prints the one-time password as a block, so it is hard to miss in the
     * startup output. It is never written anywhere else.
     */
    private void announceGeneratedPassword() {
        String rule = "=".repeat(61);
        log.warn("\n{}\n"
                        + " A one-time password was generated for the demo accounts:\n\n"
                        + "     {}\n\n"
                        + " It is not stored in the source and will differ on the next\n"
                        + " boot. Each account must choose its own password at first\n"
                        + " sign-in. Set app.seed.password to pin it instead.\n"
                        + "{}",
                rule, seedPassword, rule);
    }

    /** A standard multi-point check, so the job-card screen has something to run. */
    private void seedInspectionTemplate(SparePart brakePads) {
        InspectionTemplate template = new InspectionTemplate();
        template.setName("Standard 20-point inspection");
        template.setDescription("The routine visual and safety check carried out on every service.");

        addCheck(template, "Brakes", "Front brake pads", brakePads.getId(), new BigDecimal("1.0"));
        addCheck(template, "Brakes", "Rear brake pads", null, new BigDecimal("1.0"));
        addCheck(template, "Brakes", "Brake fluid level and condition", null, null);
        addCheck(template, "Brakes", "Handbrake travel", null, null);
        addCheck(template, "Tyres", "Front left tread and pressure", null, null);
        addCheck(template, "Tyres", "Front right tread and pressure", null, null);
        addCheck(template, "Tyres", "Rear left tread and pressure", null, null);
        addCheck(template, "Tyres", "Rear right tread and pressure", null, null);
        addCheck(template, "Tyres", "Spare wheel and jack present", null, null);
        addCheck(template, "Fluids", "Engine oil level and condition", null, null);
        addCheck(template, "Fluids", "Coolant level", null, null);
        addCheck(template, "Fluids", "Power steering fluid", null, null);
        addCheck(template, "Fluids", "Screen wash", null, null);
        addCheck(template, "Electrical", "Battery condition and terminals", null, null);
        addCheck(template, "Electrical", "Headlights and indicators", null, null);
        addCheck(template, "Electrical", "Brake lights", null, null);
        addCheck(template, "Electrical", "Wipers and washers", null, null);
        addCheck(template, "Underbody", "Exhaust condition", null, null);
        addCheck(template, "Underbody", "Suspension and shock absorbers", null, new BigDecimal("2.0"));
        addCheck(template, "Underbody", "Visible leaks", null, null);

        inspectionTemplateRepository.save(template);
    }

    private void addCheck(InspectionTemplate template, String section, String label,
                          Long suggestedPartId, BigDecimal labourHours) {
        InspectionTemplateItem item = new InspectionTemplateItem();
        item.setSection(section);
        item.setLabel(label);
        item.setOrderIndex(template.getItems().size());
        item.setSuggestedSparePartId(suggestedPartId);
        item.setSuggestedLabourHours(labourHours);
        template.addItem(item);
    }

    /** One named bundle, so quoting and job setup can be demonstrated in a click. */
    private void seedServicePackage(SparePart oil, SparePart filter) {
        ServicePackage minorService = new ServicePackage();
        minorService.setCode("SVC-MINOR");
        minorService.setName("Minor service");
        minorService.setDescription("Oil and filter change with a routine visual inspection.");
        minorService.setLabourHours(new BigDecimal("1.5"));
        minorService.setAppliesTo("Petrol, up to 2.0L");

        addPackageItem(minorService, oil, 1);
        addPackageItem(minorService, filter, 1);

        servicePackageRepository.save(minorService);
    }

    private void addPackageItem(ServicePackage servicePackage, SparePart part, int quantity) {
        ServicePackageItem item = new ServicePackageItem();
        item.setSparePart(part);
        item.setQuantity(quantity);
        servicePackage.addItem(item);
    }

    /** 18 bytes of entropy, URL-safe so it survives being copied out of a log. */
    private String randomPassword() {
        byte[] bytes = new byte[18];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private SparePart seedPart(String partNumber, String name, String category, BigDecimal price,
                               int inStock, int reorderLevel, Long supplierId, Integer warrantyMonths) {
        SparePart part = new SparePart();
        part.setPartNumber(partNumber);
        part.setName(name);
        part.setCategory(category);
        part.setUnitPrice(price);
        part.setQuantityInStock(inStock);
        part.setReorderLevel(reorderLevel);
        part.setPreferredSupplierId(supplierId);
        part.setWarrantyMonths(warrantyMonths);
        return sparePartRepository.save(part);
    }

    private User createUser(String username, String email, String fullName, Role role, Long branchId) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPassword(passwordEncoder.encode(seedPassword));
        user.setRoles(Set.of(role));
        user.setBranchId(branchId);
        user.setMustChangePassword(mustChangePassword);
        return userRepository.save(user);
    }
}
