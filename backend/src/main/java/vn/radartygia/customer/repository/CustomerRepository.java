package vn.radartygia.customer.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.radartygia.customer.entity.Customer;

public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {

    Optional<Customer> findByCif(String cif);

    boolean existsByCif(String cif);

    boolean existsByCifAndIdNot(String cif, Long id);

    List<Customer> findByCifIn(Collection<String> cifs);

    List<Customer> findAllByOrderByCifAsc();
}
