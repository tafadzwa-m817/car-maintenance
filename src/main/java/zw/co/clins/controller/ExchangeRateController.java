package zw.co.clins.controller;

import zw.co.clins.dto.ExchangeRateRequest;
import zw.co.clins.dto.ExchangeRateResponse;
import zw.co.clins.service.CurrencyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/exchange-rates")
@Tag(name = "Currencies", description = "Dual pricing and the rates behind it")
public class ExchangeRateController {

    private final CurrencyService currencyService;

    public ExchangeRateController(CurrencyService currencyService) {
        this.currencyService = currencyService;
    }

    /** Readable by anyone signed in, so the UI can price in either currency. */
    @GetMapping("/currencies")
    @Operation(summary = "The base currency and everything configured alongside it")
    public Map<String, Object> currencies() {
        return Map.of(
                "base", currencyService.baseCurrency(),
                "supported", currencyService.supportedCurrencies());
    }

    @GetMapping
    public List<ExchangeRateResponse> list(@RequestParam(required = false) String currency) {
        return currencyService.list(currency);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Record a new rate; rates are append-only and never edited")
    public ResponseEntity<ExchangeRateResponse> record(@Valid @RequestBody ExchangeRateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(currencyService.record(request));
    }
}
