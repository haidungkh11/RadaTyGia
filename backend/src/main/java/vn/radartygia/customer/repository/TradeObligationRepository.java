package vn.radartygia.customer.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.radartygia.customer.entity.TradeObligation;

public interface TradeObligationRepository extends JpaRepository<TradeObligation, Long> {

    List<TradeObligation> findByCustomerIdOrderByPaymentDateAscCodeAsc(Long customerId);

    List<TradeObligation> findAllByOrderByCodeAsc();

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);

    long countByCustomerId(Long customerId);
}
