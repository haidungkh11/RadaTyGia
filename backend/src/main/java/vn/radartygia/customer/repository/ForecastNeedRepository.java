package vn.radartygia.customer.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.radartygia.customer.entity.ForecastNeed;

public interface ForecastNeedRepository extends JpaRepository<ForecastNeed, Long> {

    List<ForecastNeed> findByCustomerIdOrderByCodeAsc(Long customerId);

    List<ForecastNeed> findAllByOrderByCodeAsc();
}
