package zw.co.clins.service;

import zw.co.clins.dto.ExchangeRateRequest;
import zw.co.clins.dto.ExchangeRateResponse;
import zw.co.clins.entity.ExchangeRate;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.repository.ExchangeRateRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Dual pricing. Amounts are stored in the currency the document was written in,
 * along with the rate that applied at the time, so historical totals never move
 * when the rate does — and reporting can still add everything up in one currency.
 */
@Service
public class CurrencyService {

    private final ExchangeRateRepository rateRepository;
    private final AuditService auditService;
    private final String baseCurrency;
    private final Set<String> supported;

    public CurrencyService(ExchangeRateRepository rateRepository,
                           AuditService auditService,
                           @Value("${app.billing.currency:USD}") String baseCurrency,
                           @Value("${app.billing.supported-currencies:USD,ZWL}") String supportedCurrencies) {
        this.rateRepository = rateRepository;
        this.auditService = auditService;
        this.baseCurrency = baseCurrency.toUpperCase(Locale.ROOT);

        Set<String> codes = new LinkedHashSet<>();
        codes.add(this.baseCurrency);
        Arrays.stream(supportedCurrencies.split(","))
                .map(String::trim)
                .filter(code -> !code.isEmpty())
                .map(code -> code.toUpperCase(Locale.ROOT))
                .forEach(codes::add);
        this.supported = codes;
    }

    public String baseCurrency() {
        return baseCurrency;
    }

    public Set<String> supportedCurrencies() {
        return supported;
    }

    /** Normalises and validates a currency code, defaulting to the base. */
    public String normalise(String currency) {
        if (currency == null || currency.isBlank()) {
            return baseCurrency;
        }
        String code = currency.trim().toUpperCase(Locale.ROOT);
        if (!supported.contains(code)) {
            throw new BadRequestException("Unsupported currency: " + code
                    + ". Configured currencies are " + supported);
        }
        return code;
    }

    /**
     * Units of {@code currency} per one unit of the base currency on a date. The
     * base currency is always 1, so no rate needs maintaining for it.
     */
    @Transactional(readOnly = true)
    public BigDecimal rateOn(String currency, LocalDate on) {
        String code = normalise(currency);
        if (code.equals(baseCurrency)) {
            return BigDecimal.ONE;
        }
        return rateRepository
                .findFirstByCurrencyAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(code, on)
                .map(ExchangeRate::getRate)
                .orElseThrow(() -> new BadRequestException(
                        "No exchange rate recorded for " + code + " on or before " + on));
    }

    /** Converts an amount in a document's currency back to the base currency. */
    public BigDecimal toBase(BigDecimal amount, BigDecimal rate) {
        if (amount == null) {
            return BigDecimal.ZERO;
        }
        if (rate == null || rate.signum() <= 0) {
            return amount;
        }
        return amount.divide(rate, 2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public List<ExchangeRateResponse> list(String currency) {
        List<ExchangeRate> rates = (currency == null || currency.isBlank())
                ? rateRepository.findAllByOrderByEffectiveFromDesc()
                : rateRepository.findByCurrencyOrderByEffectiveFromDesc(normalise(currency));
        return rates.stream().map(ExchangeRateResponse::from).toList();
    }

    /** Records a new rate. Rates are append-only; a later row supersedes an earlier one. */
    @Transactional
    public ExchangeRateResponse record(ExchangeRateRequest request) {
        String code = normalise(request.currency());
        if (code.equals(baseCurrency)) {
            throw new BadRequestException("The base currency " + baseCurrency + " is always 1");
        }

        ExchangeRate rate = new ExchangeRate();
        rate.setCurrency(code);
        rate.setRate(request.rate());
        rate.setEffectiveFrom(request.effectiveFrom() != null ? request.effectiveFrom() : LocalDate.now());
        rate.setSource(request.source());
        rate.setRecordedByUserId(SecurityUtils.currentUserId());
        ExchangeRate saved = rateRepository.save(rate);

        auditService.record("EXCHANGE_RATE_RECORDED", "ExchangeRate", saved.getId(),
                code + " = " + saved.getRate() + " per " + baseCurrency
                        + " from " + saved.getEffectiveFrom());
        return ExchangeRateResponse.from(saved);
    }
}
