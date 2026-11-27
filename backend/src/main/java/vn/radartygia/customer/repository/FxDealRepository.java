package vn.radartygia.customer.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.radartygia.customer.entity.FxDeal;

public interface FxDealRepository extends JpaRepository<FxDeal, Long> {

    List<FxDeal> findByCustomerIdOrderByTradeDateDescDealNoAsc(Long customerId);

    List<FxDeal> findAllByOrderByDealNoAsc();
}
