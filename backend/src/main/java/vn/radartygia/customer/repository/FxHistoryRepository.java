package vn.radartygia.customer.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.radartygia.customer.entity.FxHistory;

public interface FxHistoryRepository extends JpaRepository<FxHistory, Long> {

    List<FxHistory> findAllByOrderByYearAscMonthAscIdAsc();
}
