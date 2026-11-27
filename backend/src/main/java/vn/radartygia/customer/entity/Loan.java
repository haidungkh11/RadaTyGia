package vn.radartygia.customer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.radartygia.shared.persistence.AuditedEntity;

/** khoan_vay: loan contract (khế ước). */
@Entity
@Table(name = "loan")
public class Loan extends AuditedEntity {

    public record Values(String contractCode, String currency, BigDecimal outstanding, BigDecimal ratePct,
            int dayBasis, LocalDate disbursementDate, LocalDate maturityDate, int interestPeriodMonths,
            PrincipalMode principalMode) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, updatable = false)
    private Customer customer;

    @Column(name = "contract_code", nullable = false, length = 40)
    private String contractCode;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal outstanding;

    @Column(name = "rate_pct", nullable = false, precision = 9, scale = 4)
    private BigDecimal ratePct;

    @Column(name = "day_basis", nullable = false)
    private int dayBasis;

    @Column(name = "disbursement_date", nullable = false)
    private LocalDate disbursementDate;

    @Column(name = "maturity_date", nullable = false)
    private LocalDate maturityDate;

    @Column(name = "interest_period_months", nullable = false)
    private int interestPeriodMonths;

    @Enumerated(EnumType.STRING)
    @Column(name = "principal_mode", nullable = false, length = 20)
    private PrincipalMode principalMode;

    protected Loan() {
        // for JPA
    }

    public Loan(Customer customer, Values v) {
        this.customer = customer;
        update(v);
    }

    public final void update(Values v) {
        this.contractCode = v.contractCode();
        this.currency = v.currency();
        this.outstanding = v.outstanding();
        this.ratePct = v.ratePct();
        this.dayBasis = v.dayBasis();
        this.disbursementDate = v.disbursementDate();
        this.maturityDate = v.maturityDate();
        this.interestPeriodMonths = v.interestPeriodMonths();
        this.principalMode = v.principalMode();
    }

    public String summary() {
        return contractCode + " " + outstanding.toPlainString() + " " + currency + " @" + ratePct.toPlainString()
                + "%, " + disbursementDate + " → " + maturityDate;
    }

    public Long getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getContractCode() {
        return contractCode;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getOutstanding() {
        return outstanding;
    }

    public BigDecimal getRatePct() {
        return ratePct;
    }

    public int getDayBasis() {
        return dayBasis;
    }

    public LocalDate getDisbursementDate() {
        return disbursementDate;
    }

    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    public int getInterestPeriodMonths() {
        return interestPeriodMonths;
    }

    public PrincipalMode getPrincipalMode() {
        return principalMode;
    }
}
