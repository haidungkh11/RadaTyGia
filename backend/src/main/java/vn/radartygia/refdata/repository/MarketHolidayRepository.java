package vn.radartygia.refdata.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.radartygia.refdata.entity.Market;
import vn.radartygia.refdata.entity.MarketHoliday;

public interface MarketHolidayRepository extends JpaRepository<MarketHoliday, Long> {

    List<MarketHoliday> findByHolidayDateBetweenOrderByHolidayDateAscMarketAsc(LocalDate from, LocalDate to);

    List<MarketHoliday> findAllByOrderByHolidayDateAscMarketAsc();

    boolean existsByHolidayDateAndMarket(LocalDate date, Market market);
}
