package zw.co.clins.repository;

import zw.co.clins.entity.ExchangeRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, Long> {

    /** The rate in force for a currency on a given date. */
    Optional<ExchangeRate> findFirstByCurrencyAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
            String currency, LocalDate on);

    List<ExchangeRate> findByCurrencyOrderByEffectiveFromDesc(String currency);

    List<ExchangeRate> findAllByOrderByEffectiveFromDesc();
}
