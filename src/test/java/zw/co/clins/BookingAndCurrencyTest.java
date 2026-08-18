package zw.co.clins;

import zw.co.clins.dto.AppointmentRequest;
import zw.co.clins.dto.AppointmentResponse;
import zw.co.clins.dto.CapacityDay;
import zw.co.clins.dto.ExchangeRateRequest;
import zw.co.clins.entity.Appointment;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.service.AppointmentService;
import zw.co.clins.service.CurrencyService;
import zw.co.clins.support.TestAuth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Booking is the point a request becomes work, and dual pricing is the point a
 * figure stops being comparable — both worth pinning.
 */
@SpringBootTest
@ActiveProfiles("test")
class BookingAndCurrencyTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private CurrencyService currencyService;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private UserRepository userRepository;

    private Vehicle customerVehicle;

    @BeforeEach
    void setUp() {
        TestAuth.as(userRepository, "manager");
        User customer = userRepository.findByUsername("customer").orElseThrow();

        customerVehicle = new Vehicle();
        customerVehicle.setMake("Ford");
        customerVehicle.setModel("Ranger");
        customerVehicle.setYear(2019);
        customerVehicle.setLicensePlate("BKG-" + (System.nanoTime() % 100000));
        customerVehicle.setOwner(customer);
        customerVehicle = vehicleRepository.save(customerVehicle);
    }

    @AfterEach
    void tearDown() {
        TestAuth.clear();
    }

    // --- bookings -----------------------------------------------------------

    @Test
    @DisplayName("confirming a booking raises the work order for it")
    void confirmingRaisesAWorkOrder() {
        AppointmentResponse booking = appointmentService.request(new AppointmentRequest(
                userRepository.findByUsername("customer").orElseThrow().getId(),
                customerVehicle.getId(), null, LocalDate.now().plusDays(3),
                null, 90, "Brakes feel soft", null));

        assertThat(booking.status()).isEqualTo(Appointment.Status.REQUESTED);
        assertThat(booking.workOrderId()).isNull();

        AppointmentResponse confirmed = appointmentService.confirm(booking.id(), null, "Bay 2");
        assertThat(confirmed.status()).isEqualTo(Appointment.Status.CONFIRMED);
        assertThat(confirmed.workOrderId()).isNotNull();
        assertThat(confirmed.confirmedAt()).isNotNull();
    }

    @Test
    @DisplayName("only a requested booking can be confirmed")
    void cannotConfirmTwice() {
        AppointmentResponse booking = appointmentService.request(new AppointmentRequest(
                null, customerVehicle.getId(), null, LocalDate.now().plusDays(3),
                null, 60, "Service", null));
        appointmentService.confirm(booking.id(), null, null);

        assertThatThrownBy(() -> appointmentService.confirm(booking.id(), null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("REQUESTED");
    }

    @Test
    @DisplayName("a customer cannot book someone else's vehicle")
    void customersAreScopedToTheirOwnVehicles() {
        // A vehicle belonging to somebody else entirely.
        User mechanic = userRepository.findByUsername("mechanic").orElseThrow();
        Vehicle theirs = new Vehicle();
        theirs.setMake("Isuzu");
        theirs.setModel("D-Max");
        theirs.setYear(2020);
        theirs.setLicensePlate("OTH-" + (System.nanoTime() % 100000));
        theirs.setOwner(mechanic);
        vehicleRepository.save(theirs);

        TestAuth.as(userRepository, "customer");

        assertThatThrownBy(() -> appointmentService.request(new AppointmentRequest(
                null, theirs.getId(), null, LocalDate.now().plusDays(2),
                null, 60, "Not my car", null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("the capacity board reports committed minutes against available ones")
    void capacityReflectsBookings() {
        LocalDate day = LocalDate.now().plusDays(4);
        appointmentService.request(new AppointmentRequest(
                null, customerVehicle.getId(), null, day, null, 120, "Long job", null));

        List<CapacityDay> board = appointmentService.capacity(day, day);

        assertThat(board).hasSize(1);
        assertThat(board.get(0).date()).isEqualTo(day);
        assertThat(board.get(0).bookedMinutes()).isGreaterThanOrEqualTo(120);
        assertThat(board.get(0).appointmentCount()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("a backwards date range is rejected")
    void capacityRejectsABackwardsRange() {
        assertThatThrownBy(() -> appointmentService.capacity(
                LocalDate.now().plusDays(5), LocalDate.now()))
                .isInstanceOf(BadRequestException.class);
    }

    // --- currency -----------------------------------------------------------

    @Test
    @DisplayName("the base currency is always one, with no rate to maintain")
    void baseCurrencyNeedsNoRate() {
        assertThat(currencyService.rateOn(currencyService.baseCurrency(), LocalDate.now()))
                .isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("an unsupported currency is refused rather than silently accepted")
    void unsupportedCurrencyIsRefused() {
        assertThatThrownBy(() -> currencyService.normalise("XYZ"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported currency");
    }

    @Test
    @DisplayName("a blank currency falls back to the base")
    void blankCurrencyFallsBackToBase() {
        assertThat(currencyService.normalise(null)).isEqualTo(currencyService.baseCurrency());
        assertThat(currencyService.normalise("  ")).isEqualTo(currencyService.baseCurrency());
    }

    @Test
    @DisplayName("the newest rate on or before a date wins, and earlier dates keep the old one")
    void ratesSupersedeByEffectiveDate() {
        currencyService.record(new ExchangeRateRequest(
                "ZWL", new BigDecimal("100.00"), LocalDate.now().minusDays(10), "test"));
        currencyService.record(new ExchangeRateRequest(
                "ZWL", new BigDecimal("250.00"), LocalDate.now().minusDays(2), "test"));

        assertThat(currencyService.rateOn("ZWL", LocalDate.now()))
                .isEqualByComparingTo("250.00");
        assertThat(currencyService.rateOn("ZWL", LocalDate.now().minusDays(5)))
                .isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("converting to the base currency divides by the captured rate")
    void convertsToBase() {
        assertThat(currencyService.toBase(new BigDecimal("500.00"), new BigDecimal("250.00")))
                .isEqualByComparingTo("2.00");
        // No rate means the amount is already in the base currency.
        assertThat(currencyService.toBase(new BigDecimal("42.00"), null))
                .isEqualByComparingTo("42.00");
    }

    @Test
    @DisplayName("the base currency cannot have a rate recorded against it")
    void baseCurrencyRateIsRefused() {
        assertThatThrownBy(() -> currencyService.record(new ExchangeRateRequest(
                currencyService.baseCurrency(), BigDecimal.TEN, LocalDate.now(), "test")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("always 1");
    }
}
