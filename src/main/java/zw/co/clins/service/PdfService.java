package zw.co.clins.service;

import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.LineItem;
import zw.co.clins.entity.Quotation;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Renders invoices and quotations as PDF documents so they can be emailed to a
 * customer or filed, rather than existing only as JSON.
 */
@Service
public class PdfService {

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, new Color(20, 40, 80));
    private static final Font HEADING = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
    private static final Font BODY = FontFactory.getFont(FontFactory.HELVETICA, 10);
    private static final Font MUTED = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(110, 110, 110));
    private static final Font TOTAL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
    private static final Color HEADER_BG = new Color(238, 241, 246);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final String companyName;
    private final String companyAddress;
    private final String companyContact;
    private final String baseCurrency;

    public PdfService(@Value("${app.company.name:Car Maintenance Workshop}") String companyName,
                      @Value("${app.company.address:}") String companyAddress,
                      @Value("${app.company.contact:}") String companyContact,
                      @Value("${app.billing.currency:USD}") String baseCurrency) {
        this.companyName = companyName;
        this.companyAddress = companyAddress;
        this.companyContact = companyContact;
        this.baseCurrency = baseCurrency;
    }

    public byte[] renderInvoice(Invoice invoice, String customerName) {
        return render(document -> {
            header(document, "INVOICE", invoice.getId());

            PdfPTable meta = metaTable();
            metaRow(meta, "Billed to", customerName != null ? customerName : "Customer #" + invoice.getCustomerUserId());
            metaRow(meta, "Issued", invoice.getIssuedAt() == null ? "—"
                    : DATE.format(invoice.getIssuedAt().atZone(ZoneId.systemDefault())));
            metaRow(meta, "Due", invoice.getDueDate() == null ? "On receipt" : DATE.format(invoice.getDueDate()));
            metaRow(meta, "Status", invoice.getStatus().name().replace('_', ' '));
            if (invoice.getWorkOrderId() != null) {
                metaRow(meta, "Work order", "#" + invoice.getWorkOrderId());
            }
            if (invoice.getQuotationId() != null) {
                metaRow(meta, "From quotation", "#" + invoice.getQuotationId());
            }
            document.add(meta);
            document.add(spacer());

            String currency = currencyOf(invoice.getCurrency());
            document.add(linesTable(invoice.getLines(), currency));
            document.add(spacer());
            document.add(totalsTable(currency, invoice.getSubtotal(), invoice.getTaxRate(),
                    invoice.getTaxAmount(), invoice.getTotal(),
                    invoice.getAmountPaid(), invoice.getBalance()));

            // A document priced away from the base currency shows the rate it was
            // written at, so the figure can be reconciled later.
            if (!currency.equals(baseCurrency) && invoice.getExchangeRateToBase() != null) {
                document.add(new Paragraph("Rate at issue: 1 " + baseCurrency + " = "
                        + stripTrailingZeros(invoice.getExchangeRateToBase()) + " " + currency
                        + " (" + baseCurrency + " " + invoice.getBaseTotal() + ")", MUTED));
            }

            document.add(spacer());
            document.add(new Paragraph("Thank you for your business.", MUTED));
        });
    }

    public byte[] renderQuotation(Quotation quotation, String customerName) {
        return render(document -> {
            header(document, "QUOTATION", quotation.getId());

            PdfPTable meta = metaTable();
            metaRow(meta, "Prepared for", customerName != null ? customerName
                    : "Customer #" + quotation.getCustomerUserId());
            if (quotation.getTitle() != null && !quotation.getTitle().isBlank()) {
                metaRow(meta, "Subject", quotation.getTitle());
            }
            metaRow(meta, "Date", quotation.getCreatedAt() == null ? "—"
                    : DATE.format(quotation.getCreatedAt().atZone(ZoneId.systemDefault())));
            metaRow(meta, "Valid until", quotation.getValidUntil() == null ? "—"
                    : DATE.format(quotation.getValidUntil()));
            metaRow(meta, "Status", quotation.getStatus().name());
            if (quotation.getVehicleId() != null) {
                metaRow(meta, "Vehicle", "#" + quotation.getVehicleId());
            }
            document.add(meta);
            document.add(spacer());

            String currency = currencyOf(quotation.getCurrency());
            document.add(linesTable(quotation.getLines(), currency));
            document.add(spacer());
            document.add(totalsTable(currency, quotation.getSubtotal(), quotation.getTaxRate(),
                    quotation.getTaxAmount(), quotation.getTotal(), null, null));

            document.add(spacer());
            document.add(new Paragraph(
                    "This quotation is an estimate. Work begins once it is accepted.", MUTED));
        });
    }

    // --- building blocks ----------------------------------------------------

    private interface Body {
        void write(Document document) throws DocumentException;
    }

    private byte[] render(Body body) {
        Document document = new Document(PageSize.A4, 42, 42, 46, 46);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            body.write(document);
            document.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Failed to render PDF", e);
        }
        return out.toByteArray();
    }

    private void header(Document document, String docType, Long number) throws DocumentException {
        Paragraph company = new Paragraph(companyName, TITLE);
        document.add(company);

        if (!companyAddress.isBlank()) {
            document.add(new Paragraph(companyAddress, MUTED));
        }
        if (!companyContact.isBlank()) {
            document.add(new Paragraph(companyContact, MUTED));
        }

        Paragraph title = new Paragraph(docType + "  #" + number,
                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14));
        title.setSpacingBefore(16f);
        title.setSpacingAfter(10f);
        document.add(title);
    }

    private PdfPTable metaTable() {
        PdfPTable table = new PdfPTable(new float[]{1f, 3f});
        table.setWidthPercentage(60);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);
        return table;
    }

    private void metaRow(PdfPTable table, String label, String value) {
        table.addCell(borderless(new Phrase(label, HEADING)));
        table.addCell(borderless(new Phrase(value, BODY)));
    }

    private PdfPTable linesTable(List<LineItem> lines, String currency) {
        PdfPTable table = new PdfPTable(new float[]{5f, 1.2f, 1.8f, 1.8f});
        table.setWidthPercentage(100);

        for (String heading : new String[]{"Description", "Qty", "Unit price", "Amount"}) {
            PdfPCell cell = new PdfPCell(new Phrase(heading, HEADING));
            cell.setBackgroundColor(HEADER_BG);
            cell.setPadding(6f);
            cell.setHorizontalAlignment(heading.equals("Description") ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            table.addCell(cell);
        }

        for (LineItem line : lines) {
            table.addCell(bodyCell(line.getDescription(), Element.ALIGN_LEFT));
            table.addCell(bodyCell(stripTrailingZeros(line.getQuantity()), Element.ALIGN_RIGHT));
            table.addCell(bodyCell(money(currency, line.getUnitPrice()), Element.ALIGN_RIGHT));
            table.addCell(bodyCell(money(currency, line.getLineTotal()), Element.ALIGN_RIGHT));
        }

        if (lines.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("No line items", MUTED));
            empty.setColspan(4);
            empty.setPadding(8f);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
        }
        return table;
    }

    private PdfPTable totalsTable(String currency, BigDecimal subtotal, BigDecimal taxRate,
                                  BigDecimal taxAmount, BigDecimal total,
                                  BigDecimal amountPaid, BigDecimal balance) {
        PdfPTable table = new PdfPTable(new float[]{3f, 1.6f});
        table.setWidthPercentage(45);
        table.setHorizontalAlignment(Element.ALIGN_RIGHT);

        totalsRow(table, "Subtotal", money(currency, subtotal), BODY);
        totalsRow(table, "Tax (" + stripTrailingZeros(taxRate) + "%)", money(currency, taxAmount), BODY);
        totalsRow(table, "Total", money(currency, total), TOTAL);

        if (amountPaid != null && amountPaid.signum() > 0) {
            totalsRow(table, "Paid", money(currency, amountPaid), BODY);
            totalsRow(table, "Balance due", money(currency, balance), TOTAL);
        }
        return table;
    }

    private void totalsRow(PdfPTable table, String label, String value, Font font) {
        PdfPCell labelCell = borderless(new Phrase(label, font));
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        PdfPCell valueCell = borderless(new Phrase(value, font));
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(labelCell);
        table.addCell(valueCell);
    }

    private PdfPCell bodyCell(String text, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", BODY));
        cell.setPadding(6f);
        cell.setHorizontalAlignment(alignment);
        return cell;
    }

    private PdfPCell borderless(Phrase phrase) {
        PdfPCell cell = new PdfPCell(phrase);
        cell.setBorder(0);
        cell.setPadding(3f);
        return cell;
    }

    private Paragraph spacer() {
        Paragraph p = new Paragraph(" ", BODY);
        p.setSpacingAfter(6f);
        return p;
    }

    private String money(String currency, BigDecimal value) {
        BigDecimal amount = value != null ? value : BigDecimal.ZERO;
        return currency + " " + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String currencyOf(String documentCurrency) {
        return documentCurrency != null && !documentCurrency.isBlank() ? documentCurrency : baseCurrency;
    }

    private String stripTrailingZeros(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
    }
}
