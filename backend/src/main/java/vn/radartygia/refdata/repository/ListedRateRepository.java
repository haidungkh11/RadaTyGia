package vn.radartygia.refdata.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.radartygia.refdata.entity.ListedRate;

public interface ListedRateRepository extends JpaRepository<ListedRate, Long> {

    List<ListedRate> findByCurrencyOrderByRateDateAsc(String currency);

    List<ListedRate> findAllByOrderByCurrencyAscRateDateAsc();

    long countByCurrency(String currency);

    /** First and last rate date of a currency: one row [min, max] (both null when empty). */
    @Query("select min(r.rateDate), max(r.rateDate) from ListedRate r where r.currency = :currency")
    List<Object[]> dateRange(@Param("currency") String currency);

    @Modifying
    @Query("delete from ListedRate r where r.currency = :currency")
    int deleteByCurrency(@Param("currency") String currency);
}
