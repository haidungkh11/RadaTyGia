package vn.radartygia.customer.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.radartygia.customer.entity.Loan;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    List<Loan> findByCustomerIdOrderByMaturityDateAsc(Long customerId);

    List<Loan> findAllByOrderByContractCodeAsc();

    boolean existsByContractCode(String contractCode);

    boolean existsByContractCodeAndIdNot(String contractCode, Long id);

    long countByCustomerId(Long customerId);
}
