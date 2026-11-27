package vn.radartygia.customer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.shared.persistence.AuditedEntity;
import vn.radartygia.user.entity.User;

/** khach_hang. {@code primaryRm} = người phụ trách chính; it labels cards but never limits access (spec 3.3). */
@Entity
@Table(name = "customer")
public class Customer extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String cif;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 20)
    private String segment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "primary_rm_id")
    private User primaryRm;

    @Column(name = "main_revenue_currency", nullable = false, length = 3)
    private String mainRevenueCurrency;

    @Column(name = "usd_loan_eligible", nullable = false)
    private boolean usdLoanEligible;

    @Column(name = "derivative_limit_usd", nullable = false, precision = 19, scale = 2)
    private BigDecimal derivativeLimitUsd;

    @Column(name = "fx_loan_limit_usd", precision = 19, scale = 2)
    private BigDecimal fxLoanLimitUsd;

    protected Customer() {
        // for JPA
    }

    public Customer(String cif) {
        this.cif = cif;
    }

    public void update(String cif, String name, String segment, Branch branch, User primaryRm,
            String mainRevenueCurrency, boolean usdLoanEligible, BigDecimal derivativeLimitUsd,
            BigDecimal fxLoanLimitUsd) {
        this.cif = cif;
        this.name = name;
        this.segment = segment;
        this.branch = branch;
        this.primaryRm = primaryRm;
        this.mainRevenueCurrency = mainRevenueCurrency;
        this.usdLoanEligible = usdLoanEligible;
        this.derivativeLimitUsd = derivativeLimitUsd;
        this.fxLoanLimitUsd = fxLoanLimitUsd;
    }

    public String summary() {
        return cif + " — " + name + " (" + branch.getCode() + ", RM: "
                + (primaryRm == null ? "—" : primaryRm.getUsername()) + ", hạn mức PS: "
                + derivativeLimitUsd.toPlainString() + " USD)";
    }

    public Long getId() {
        return id;
    }

    public String getCif() {
        return cif;
    }

    public String getName() {
        return name;
    }

    public String getSegment() {
        return segment;
    }

    public Branch getBranch() {
        return branch;
    }

    public User getPrimaryRm() {
        return primaryRm;
    }

    public String getMainRevenueCurrency() {
        return mainRevenueCurrency;
    }

    public boolean isUsdLoanEligible() {
        return usdLoanEligible;
    }

    public BigDecimal getDerivativeLimitUsd() {
        return derivativeLimitUsd;
    }

    public BigDecimal getFxLoanLimitUsd() {
        return fxLoanLimitUsd;
    }
}
