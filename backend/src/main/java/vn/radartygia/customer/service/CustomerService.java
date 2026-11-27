package vn.radartygia.customer.service;

import java.util.List;
import org.springframework.data.domain.Pageable;
import vn.radartygia.customer.dto.CustomerRequest;
import vn.radartygia.customer.dto.CustomerResponse;
import vn.radartygia.customer.dto.CustomerSearchCriteria;
import vn.radartygia.customer.dto.ForecastNeedResponse;
import vn.radartygia.customer.dto.FxDealResponse;
import vn.radartygia.customer.dto.LoanRequest;
import vn.radartygia.customer.dto.LoanResponse;
import vn.radartygia.customer.dto.ObligationRequest;
import vn.radartygia.customer.dto.ObligationResponse;
import vn.radartygia.customer.dto.RmOption;
import vn.radartygia.shared.web.PageResponse;

/**
 * Customers and their manual-entry data (customers, trade obligations, loans) plus read access to the imported
 * tables. Every method is scoped by the actor's branch (spec 3.4): head office sees all branches; RM / LD_CN only
 * their own branch (403 CUSTOMER_OUT_OF_BRANCH otherwise); any other role is refused.
 */
public interface CustomerService {

    PageResponse<CustomerResponse> search(CustomerSearchCriteria criteria, Pageable pageable, String actor);

    CustomerResponse get(Long id, String actor);

    /** Active RMs of a branch the actor may manage (options for "Phụ trách"). */
    List<RmOption> rmOptions(Long branchId, String actor);

    /** Duplicate CIF → 409 CUSTOMER_DUPLICATE; RM must be an active RM of the branch (400 INVALID_PRIMARY_RM). */
    CustomerResponse create(CustomerRequest request, String actor);

    /** Requires the current version (409 CUSTOMER_STALE). */
    CustomerResponse update(Long id, CustomerRequest request, String actor);

    /** Hard delete together with the customer's obligations, loans and imported rows; audited. */
    void delete(Long id, String actor);

    List<ObligationResponse> obligations(Long customerId, String actor);

    /** Duplicate code → 409 OBLIGATION_DUPLICATE; UPAS needs rate and financed days. */
    ObligationResponse createObligation(Long customerId, ObligationRequest request, String actor);

    ObligationResponse updateObligation(Long id, ObligationRequest request, String actor);

    void deleteObligation(Long id, String actor);

    List<LoanResponse> loans(Long customerId, String actor);

    LoanResponse createLoan(Long customerId, LoanRequest request, String actor);

    LoanResponse updateLoan(Long id, LoanRequest request, String actor);

    void deleteLoan(Long id, String actor);

    List<ForecastNeedResponse> forecastNeeds(Long customerId, String actor);

    List<FxDealResponse> deals(Long customerId, String actor);
}
