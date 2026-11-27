package vn.radartygia.costprice.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.radartygia.costprice.entity.CostPrice;

public interface CostPriceRepository extends JpaRepository<CostPrice, Long>, JpaSpecificationExecutor<CostPrice> {

    Optional<CostPrice> findByBaseCurrencyAndQuoteCurrencyAndDataDate(String baseCurrency, String quoteCurrency,
            LocalDate dataDate);

    boolean existsByBaseCurrencyAndQuoteCurrencyAndDataDate(String baseCurrency, String quoteCurrency,
            LocalDate dataDate);

    /** Distinct base currencies that have at least one record for the quote currency, alphabetically. */
    @Query("select distinct c.baseCurrency from CostPrice c where c.quoteCurrency = :quote order by c.baseCurrency")
    List<String> findBaseCurrencies(@Param("quote") String quoteCurrency);

    boolean existsByBaseCurrencyAndQuoteCurrencyAndDataDateAndIdNot(String baseCurrency, String quoteCurrency,
            LocalDate dataDate, Long id);
}
