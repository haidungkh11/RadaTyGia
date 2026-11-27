package vn.radartygia.customer.service.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.branch.service.BranchService;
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
import vn.radartygia.customer.entity.Customer;
import vn.radartygia.customer.entity.Loan;
import vn.radartygia.customer.entity.ObligationType;
import vn.radartygia.customer.entity.TradeObligation;
import vn.radartygia.customer.repository.CustomerRepository;
import vn.radartygia.customer.repository.ForecastNeedRepository;
import vn.radartygia.customer.repository.FxDealRepository;
import vn.radartygia.customer.repository.LoanRepository;
import vn.radartygia.customer.repository.TradeObligationRepository;
import vn.radartygia.customer.service.CustomerService;
import vn.radartygia.pricing.domain.HedgePolicy;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.PageResponse;
import vn.radartygia.user.dto.UserRef;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.User;
import vn.radartygia.user.service.UserService;

@Service
public class CustomerServiceImpl implements CustomerService {

    private static final String T_CUSTOMER = "CUSTOMER";
    private static final String T_OBLIGATION = "OBLIGATION";
    private static final String T_LOAN = "LOAN";

    private final CustomerRepository customers;
    private final TradeObligationRepository obligations;
    private final LoanRepository loans;
    private final ForecastNeedRepository forecastNeeds;
    private final FxDealRepository deals;
    private final BranchService branchService;
    private final UserService userService;
    private final AuditService auditService;
    private final EntityManager entityManager;

    public CustomerServiceImpl(CustomerRepository customers, TradeObligationRepository obligations,
            LoanRepository loans, ForecastNeedRepository forecastNeeds, FxDealRepository deals,
            BranchService branchService, UserService userService, AuditService auditService,
            EntityManager entityManager) {
        this.customers = customers;
        this.obligations = obligations;
        this.loans = loans;
        this.forecastNeeds = forecastNeeds;
        this.deals = deals;
        this.branchService = branchService;
        this.userService = userService;
        this.auditService = auditService;
        this.entityManager = entityManager;
    }

    // ================================================================= customers

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(CustomerSearchCriteria criteria, Pageable pageable, String actor) {
        Long scope = scopeBranch(actorRef(actor));
        Long branch = scope != null ? scope : criteria.branchId();
        return PageResponse.from(customers.findAll(matching(criteria.q(), branch), pageable), CustomerResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse get(Long id, String actor) {
        return CustomerResponse.from(loadCustomer(id, actorRef(actor)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RmOption> rmOptions(Long branchId, String actor) {
        assertBranchInScope(actorRef(actor), branchId);
        return userService.activeUsers(Role.RM, branchId).stream().map(RmOption::from).toList();
    }

    @Override
    @Transactional
    public CustomerResponse create(CustomerRequest request, String actor) {
        UserRef a = actorRef(actor);
        assertBranchInScope(a, request.branchId());
        String cif = request.cif().strip().toUpperCase(Locale.ROOT);
        if (customers.existsByCif(cif)) {
            throw duplicateCif(cif);
        }
        Customer c = new Customer(cif);
        apply(c, cif, request);
        customers.saveAndFlush(c);
        auditService.record(AuditAction.CUSTOMER_CREATED, T_CUSTOMER, id(c.getId()), cif, c.summary());
        return CustomerResponse.from(c);
    }

    @Override
    @Transactional
    public CustomerResponse update(Long id, CustomerRequest request, String actor) {
        UserRef a = actorRef(actor);
        Customer c = loadCustomer(id, a);
        assertVersion(request.version(), c.getVersion(), "CUSTOMER_STALE");
        assertBranchInScope(a, request.branchId());
        String cif = request.cif().strip().toUpperCase(Locale.ROOT);
        if (customers.existsByCifAndIdNot(cif, id)) {
            throw duplicateCif(cif);
        }
        String before = c.summary();
        apply(c, cif, request);
        customers.flush();
        auditService.record(AuditAction.CUSTOMER_UPDATED, T_CUSTOMER, id(id), cif, before + " → " + c.summary());
        return CustomerResponse.from(c);
    }

    @Override
    @Transactional
    public void delete(Long id, String actor) {
        Customer c = loadCustomer(id, actorRef(actor));
        String details = c.summary() + "; nghĩa vụ: " + obligations.countByCustomerId(id) + ", khoản vay: "
                + loans.countByCustomerId(id);
        auditService.record(AuditAction.CUSTOMER_DELETED, T_CUSTOMER, id(id), c.getCif(), details);
        customers.delete(c);
    }

    private void apply(Customer c, String cif, CustomerRequest r) {
        Branch branch = branchService.requireActive(r.branchId());
        User rm = null;
        if (r.primaryRmId() != null) {
            UserRef ref = userService.findRef(r.primaryRmId())
                    .orElseThrow(() -> badRequest("INVALID_PRIMARY_RM", "Không tìm thấy cán bộ phụ trách."));
            if (ref.role() != Role.RM || !ref.active() || !branch.getId().equals(ref.branchId())) {
                throw badRequest("INVALID_PRIMARY_RM",
                        "Người phụ trách phải là cán bộ KDNT đang hoạt động của chi nhánh " + branch.getCode() + ".");
            }
            rm = entityManager.getReference(User.class, ref.id());
        }
        c.update(cif, r.name().strip(), r.segment().strip(), branch, rm, currency(r.mainRevenueCurrency(), true),
                r.usdLoanEligible(), new BigDecimal(r.derivativeLimitUsd()).setScale(2, RoundingMode.UNNECESSARY),
                decimal(r.fxLoanLimitUsd(), 2));
    }

    // ================================================================= obligations

    @Override
    @Transactional(readOnly = true)
    public List<ObligationResponse> obligations(Long customerId, String actor) {
        loadCustomer(customerId, actorRef(actor));
        return obligations.findByCustomerIdOrderByPaymentDateAscCodeAsc(customerId).stream()
                .map(CustomerServiceImpl::toResponse).toList();
    }

    @Override
    @Transactional
    public ObligationResponse createObligation(Long customerId, ObligationRequest request, String actor) {
        Customer c = loadCustomer(customerId, actorRef(actor));
        TradeObligation.Values v = obligationValues(request);
        if (obligations.existsByCode(v.code())) {
            throw duplicateObligation(v.code());
        }
        TradeObligation o = obligations.saveAndFlush(new TradeObligation(c, v));
        auditService.record(AuditAction.OBLIGATION_CREATED, T_OBLIGATION, id(o.getId()), o.getCode(),
                c.getCif() + ": " + o.summary());
        return toResponse(o);
    }

    @Override
    @Transactional
    public ObligationResponse updateObligation(Long id, ObligationRequest request, String actor) {
        TradeObligation o = obligations.findById(id).orElseThrow(() -> notFound("OBLIGATION_NOT_FOUND",
                "Không tìm thấy nghĩa vụ."));
        assertInScope(actorRef(actor), o.getCustomer());
        assertVersion(request.version(), o.getVersion(), "OBLIGATION_STALE");
        TradeObligation.Values v = obligationValues(request);
        if (obligations.existsByCodeAndIdNot(v.code(), id)) {
            throw duplicateObligation(v.code());
        }
        String before = o.summary();
        o.update(v);
        obligations.flush();
        auditService.record(AuditAction.OBLIGATION_UPDATED, T_OBLIGATION, id(id), o.getCode(),
                before + " → " + o.summary());
        return toResponse(o);
    }

    @Override
    @Transactional
    public void deleteObligation(Long id, String actor) {
        TradeObligation o = obligations.findById(id).orElseThrow(() -> notFound("OBLIGATION_NOT_FOUND",
                "Không tìm thấy nghĩa vụ."));
        assertInScope(actorRef(actor), o.getCustomer());
        auditService.record(AuditAction.OBLIGATION_DELETED, T_OBLIGATION, id(id), o.getCode(), o.summary());
        obligations.delete(o);
    }

    private static ObligationResponse toResponse(TradeObligation o) {
        BigDecimal obligation = o.getType() == ObligationType.UPAS
                ? HedgePolicy.upasObligation(o.getAmount(), o.getUpasRatePct(), o.getFinancedDays())
                : o.getAmount();
        return ObligationResponse.from(o, obligation);
    }

    private static TradeObligation.Values obligationValues(ObligationRequest r) {
        if (r.paymentDate().isBefore(r.issueDate())) {
            throw badRequest("INVALID_DATES", "Ngày thanh toán không được trước ngày phát sinh.");
        }
        BigDecimal upasRate = decimal(r.upasRatePct(), 4);
        Integer financedDays = r.financedDays();
        if (r.type() == ObligationType.UPAS) {
            if (upasRate == null || financedDays == null) {
                throw badRequest("UPAS_TERMS_REQUIRED", "Khoản UPAS cần lãi UPAS (%/năm) và số ngày tài trợ.");
            }
        } else {
            upasRate = null;
            financedDays = null;
        }
        String currency = currency(r.currency(), false);
        return new TradeObligation.Values(r.code().strip().toUpperCase(Locale.ROOT), r.type(), r.direction(),
                currency, positive(r.amount(), 2, "Số tiền"), r.issueDate(), r.paymentDate(), upasRate, financedDays,
                blankToNull(r.linkedContract()), blankToNull(r.counterparty()), positiveOrNull(r.issueRate()),
                positiveOrNull(r.issueForwardRate()), positiveOrNull(r.planRate()));
    }

    // ================================================================= loans

    @Override
    @Transactional(readOnly = true)
    public List<LoanResponse> loans(Long customerId, String actor) {
        loadCustomer(customerId, actorRef(actor));
        return loans.findByCustomerIdOrderByMaturityDateAsc(customerId).stream().map(LoanResponse::from).toList();
    }

    @Override
    @Transactional
    public LoanResponse createLoan(Long customerId, LoanRequest request, String actor) {
        Customer c = loadCustomer(customerId, actorRef(actor));
        Loan.Values v = loanValues(request);
        if (loans.existsByContractCode(v.contractCode())) {
            throw duplicateLoan(v.contractCode());
        }
        Loan l = loans.saveAndFlush(new Loan(c, v));
        auditService.record(AuditAction.LOAN_CREATED, T_LOAN, id(l.getId()), l.getContractCode(),
                c.getCif() + ": " + l.summary());
        return LoanResponse.from(l);
    }

    @Override
    @Transactional
    public LoanResponse updateLoan(Long id, LoanRequest request, String actor) {
        Loan l = loans.findById(id).orElseThrow(() -> notFound("LOAN_NOT_FOUND", "Không tìm thấy khoản vay."));
        assertInScope(actorRef(actor), l.getCustomer());
        assertVersion(request.version(), l.getVersion(), "LOAN_STALE");
        Loan.Values v = loanValues(request);
        if (loans.existsByContractCodeAndIdNot(v.contractCode(), id)) {
            throw duplicateLoan(v.contractCode());
        }
        String before = l.summary();
        l.update(v);
        loans.flush();
        auditService.record(AuditAction.LOAN_UPDATED, T_LOAN, id(id), l.getContractCode(),
                before + " → " + l.summary());
        return LoanResponse.from(l);
    }

    @Override
    @Transactional
    public void deleteLoan(Long id, String actor) {
        Loan l = loans.findById(id).orElseThrow(() -> notFound("LOAN_NOT_FOUND", "Không tìm thấy khoản vay."));
        assertInScope(actorRef(actor), l.getCustomer());
        auditService.record(AuditAction.LOAN_DELETED, T_LOAN, id(id), l.getContractCode(), l.summary());
        loans.delete(l);
    }

    private static Loan.Values loanValues(LoanRequest r) {
        if (r.dayBasis() != 360 && r.dayBasis() != 365) {
            throw badRequest("INVALID_DAY_BASIS", "Cơ sở tính lãi phải là 360 hoặc 365.");
        }
        if (!r.maturityDate().isAfter(r.disbursementDate())) {
            throw badRequest("INVALID_DATES", "Ngày đáo hạn phải sau ngày giải ngân.");
        }
        return new Loan.Values(r.contractCode().strip().toUpperCase(Locale.ROOT), currency(r.currency(), true),
                positive(r.outstanding(), 2, "Dư nợ"), new BigDecimal(r.ratePct()).setScale(4, RoundingMode.UNNECESSARY),
                r.dayBasis(), r.disbursementDate(), r.maturityDate(), r.interestPeriodMonths(), r.principalMode());
    }

    // ================================================================= imported tables (read only)

    @Override
    @Transactional(readOnly = true)
    public List<ForecastNeedResponse> forecastNeeds(Long customerId, String actor) {
        loadCustomer(customerId, actorRef(actor));
        return forecastNeeds.findByCustomerIdOrderByCodeAsc(customerId).stream().map(ForecastNeedResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FxDealResponse> deals(Long customerId, String actor) {
        loadCustomer(customerId, actorRef(actor));
        return deals.findByCustomerIdOrderByTradeDateDescDealNoAsc(customerId).stream().map(FxDealResponse::from)
                .toList();
    }

    // ================================================================= scoping

    private UserRef actorRef(String username) {
        return userService.findRef(username).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Phiên đăng nhập không hợp lệ."));
    }

    /** null = all branches (head office); otherwise the only branch the actor may see. */
    private static Long scopeBranch(UserRef a) {
        if (a.seesAllBranches()) {
            return null;
        }
        if (!a.role().requiresBranch() || a.branchId() == null) {
            throw forbidden("FORBIDDEN", "Vai trò hiện tại không có quyền xem dữ liệu khách hàng theo chi nhánh.");
        }
        return a.branchId();
    }

    private static void assertBranchInScope(UserRef a, Long branchId) {
        Long scope = scopeBranch(a);
        if (scope != null && !scope.equals(branchId)) {
            throw forbidden("CUSTOMER_OUT_OF_BRANCH", "Khách hàng không thuộc chi nhánh của bạn.");
        }
    }

    private static void assertInScope(UserRef a, Customer c) {
        assertBranchInScope(a, c.getBranch().getId());
    }

    private Customer loadCustomer(Long id, UserRef a) {
        Customer c = customers.findById(id).orElseThrow(() -> notFound("CUSTOMER_NOT_FOUND",
                "Không tìm thấy khách hàng."));
        assertInScope(a, c);
        return c;
    }

    private static Specification<Customer> matching(String q, Long branchId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branch").get("id"), branchId));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%")
                        .replace("_", "\\_") + "%";
                predicates.add(cb.or(cb.like(cb.lower(root.get("cif")), like, '\\'),
                        cb.like(cb.lower(root.get("name")), like, '\\')));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    // ================================================================= helpers

    private static String currency(String code, boolean allowVnd) {
        String c = code.strip().toUpperCase(Locale.ROOT);
        try {
            Currency.getInstance(c);
        } catch (IllegalArgumentException e) {
            throw badRequest("INVALID_CURRENCY", "Mã tiền tệ không hợp lệ theo ISO 4217.");
        }
        if (!allowVnd && "VND".equals(c)) {
            throw badRequest("INVALID_CURRENCY", "Nghĩa vụ phải bằng ngoại tệ (khác VND).");
        }
        return c;
    }

    private static BigDecimal positive(String value, int scale, String label) {
        BigDecimal v = new BigDecimal(value).setScale(scale, RoundingMode.UNNECESSARY);
        if (v.signum() <= 0) {
            throw badRequest("INVALID_AMOUNT", label + " phải lớn hơn 0.");
        }
        return v;
    }

    private static BigDecimal positiveOrNull(String value) {
        return value == null || value.isBlank() ? null : positive(value, 6, "Tỷ giá");
    }

    private static BigDecimal decimal(String value, int scale) {
        return value == null || value.isBlank() ? null : new BigDecimal(value).setScale(scale, RoundingMode.UNNECESSARY);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static void assertVersion(Long requested, long current, String code) {
        if (requested == null || requested != current) {
            throw new ApiException(HttpStatus.CONFLICT, code,
                    "Bản ghi đã được người khác cập nhật. Vui lòng tải lại rồi thử lại.");
        }
    }

    private static String id(Long id) {
        return String.valueOf(id);
    }

    private static ApiException duplicateCif(String cif) {
        return new ApiException(HttpStatus.CONFLICT, "CUSTOMER_DUPLICATE", "Đã có khách hàng CIF " + cif + ".");
    }

    private static ApiException duplicateObligation(String code) {
        return new ApiException(HttpStatus.CONFLICT, "OBLIGATION_DUPLICATE", "Đã có khoản " + code + ".");
    }

    private static ApiException duplicateLoan(String code) {
        return new ApiException(HttpStatus.CONFLICT, "LOAN_DUPLICATE", "Đã có khế ước " + code + ".");
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static ApiException forbidden(String code, String message) {
        return new ApiException(HttpStatus.FORBIDDEN, code, message);
    }

    private static ApiException notFound(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }
}
