package zw.co.clins;

import zw.co.clins.dto.InvoiceResponse;
import zw.co.clins.dto.PaymentRequest;
import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.LineItem;
import zw.co.clins.entity.PaymentMethod;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.service.InvoiceService;
import zw.co.clins.support.TestAuth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The payment ledger is what the income figures are built from, so the rules
 * that keep it reconciled with the invoice are worth pinning down.
 */
@SpringBootTest
@ActiveProfiles("test")
class InvoicePaymentTest {

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private UserRepository userRepository;

    private Long customerId;

    @BeforeEach
    void signInAsManager() {
        TestAuth.as(userRepository, "manager");
        customerId = userRepository.findByUsername("customer").orElseThrow().getId();
    }

    @AfterEach
    void signOut() {
        TestAuth.clear();
    }

    /** A standalone 100.00 invoice with no tax, so the arithmetic is obvious. */
    private Invoice anInvoiceFor(String amount) {
        Invoice invoice = new Invoice();
        invoice.setCustomerUserId(customerId);
        invoice.setLines(List.of(new LineItem("Diagnostics", BigDecimal.ONE, new BigDecimal(amount))));
        invoice.setTaxRate(BigDecimal.ZERO);
        return invoiceRepository.save(invoice);
    }

    @Test
    @DisplayName("a part payment moves the invoice to PARTIALLY_PAID and leaves the remainder owing")
    void partialPaymentLeavesABalance() {
        Invoice invoice = anInvoiceFor("100.00");

        invoiceService.recordPayment(invoice.getId(),
                new PaymentRequest(new BigDecimal("40.00"), PaymentMethod.CASH, "R-1", null, null));

        InvoiceResponse after = invoiceService.get(invoice.getId());
        assertThat(after.status()).isEqualTo(Invoice.Status.PARTIALLY_PAID);
        assertThat(after.amountPaid()).isEqualByComparingTo("40.00");
        assertThat(after.balance()).isEqualByComparingTo("60.00");
        assertThat(after.paidAt()).isNull();
    }

    @Test
    @DisplayName("payments accumulate until the invoice is settled")
    void payingTheRemainderSettlesTheInvoice() {
        Invoice invoice = anInvoiceFor("100.00");

        invoiceService.recordPayment(invoice.getId(),
                new PaymentRequest(new BigDecimal("40.00"), PaymentMethod.CASH, null, null, null));
        invoiceService.recordPayment(invoice.getId(),
                new PaymentRequest(new BigDecimal("60.00"), PaymentMethod.BANK_TRANSFER, null, null, null));

        InvoiceResponse after = invoiceService.get(invoice.getId());
        assertThat(after.status()).isEqualTo(Invoice.Status.PAID);
        assertThat(after.balance()).isEqualByComparingTo("0.00");
        assertThat(after.paidAt()).isNotNull();
        assertThat(invoiceService.listPayments(invoice.getId())).hasSize(2);
    }

    @Test
    @DisplayName("omitting the amount settles the whole outstanding balance")
    void omittedAmountSettlesTheBalance() {
        Invoice invoice = anInvoiceFor("250.00");

        invoiceService.recordPayment(invoice.getId(),
                new PaymentRequest(null, PaymentMethod.MOBILE_MONEY, "EC-9", null, null));

        assertThat(invoiceService.get(invoice.getId()).status()).isEqualTo(Invoice.Status.PAID);
    }

    @Test
    @DisplayName("overpayment is refused rather than silently creating a credit")
    void overpaymentIsRefused() {
        Invoice invoice = anInvoiceFor("100.00");

        assertThatThrownBy(() -> invoiceService.recordPayment(invoice.getId(),
                new PaymentRequest(new BigDecimal("100.01"), PaymentMethod.CASH, null, null, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exceeds the outstanding balance");
    }

    @Test
    @DisplayName("voiding a payment re-derives the invoice status from what is left")
    void voidingAPaymentRestoresTheBalance() {
        Invoice invoice = anInvoiceFor("100.00");

        invoiceService.recordPayment(invoice.getId(),
                new PaymentRequest(new BigDecimal("100.00"), PaymentMethod.CASH, null, null, null));
        assertThat(invoiceService.get(invoice.getId()).status()).isEqualTo(Invoice.Status.PAID);

        Long paymentId = invoiceService.listPayments(invoice.getId()).get(0).id();
        invoiceService.voidPayment(invoice.getId(), paymentId);

        InvoiceResponse after = invoiceService.get(invoice.getId());
        assertThat(after.status()).isEqualTo(Invoice.Status.UNPAID);
        assertThat(after.balance()).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("an invoice with money against it cannot be cancelled")
    void paidInvoiceCannotBeCancelled() {
        Invoice invoice = anInvoiceFor("100.00");
        invoiceService.recordPayment(invoice.getId(),
                new PaymentRequest(new BigDecimal("10.00"), PaymentMethod.CASH, null, null, null));

        assertThatThrownBy(() -> invoiceService.cancel(invoice.getId()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("void them before cancelling");
    }
}
