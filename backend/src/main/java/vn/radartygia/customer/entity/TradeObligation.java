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

/** nghia_vu_tttm: one trade document (khoản). {@code code} = ma_khoan, unique system-wide. */
@Entity
@Table(name = "trade_obligation")
public class TradeObligation extends AuditedEntity {

    /** All fields of an obligation except identity / customer, validated by the service. */
    public record Values(String code, ObligationType type, Direction direction, String currency, BigDecimal amount,
            LocalDate issueDate, LocalDate paymentDate, BigDecimal upasRatePct, Integer financedDays,
            String linkedContract, String counterparty, BigDecimal issueRate, BigDecimal issueForwardRate,
            BigDecimal planRate) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, updatable = false)
    private Customer customer;

    @Column(nullable = false, length = 40)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ObligationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Direction direction;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Column(name = "upas_rate_pct", precision = 9, scale = 4)
    private BigDecimal upasRatePct;

    @Column(name = "financed_days")
    private Integer financedDays;

    @Column(name = "linked_contract", length = 40)
    private String linkedContract;

    @Column(length = 200)
    private String counterparty;

    @Column(name = "issue_rate", precision = 19, scale = 6)
    private BigDecimal issueRate;

    @Column(name = "issue_forward_rate", precision = 19, scale = 6)
    private BigDecimal issueForwardRate;

    @Column(name = "plan_rate", precision = 19, scale = 6)
    private BigDecimal planRate;

    protected TradeObligation() {
        // for JPA
    }

    public TradeObligation(Customer customer, Values v) {
        this.customer = customer;
        update(v);
    }

    public final void update(Values v) {
        this.code = v.code();
        this.type = v.type();
        this.direction = v.direction();
        this.currency = v.currency();
        this.amount = v.amount();
        this.issueDate = v.issueDate();
        this.paymentDate = v.paymentDate();
        this.upasRatePct = v.upasRatePct();
        this.financedDays = v.financedDays();
        this.linkedContract = v.linkedContract();
        this.counterparty = v.counterparty();
        this.issueRate = v.issueRate();
        this.issueForwardRate = v.issueForwardRate();
        this.planRate = v.planRate();
    }

    public String summary() {
        return code + " " + type + " " + direction.code() + " " + amount.toPlainString() + " " + currency
                + ", phát hành " + issueDate + ", thanh toán " + paymentDate;
    }

    public Long getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getCode() {
        return code;
    }

    public ObligationType getType() {
        return type;
    }

    public Direction getDirection() {
        return direction;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public BigDecimal getUpasRatePct() {
        return upasRatePct;
    }

    public Integer getFinancedDays() {
        return financedDays;
    }

    public String getLinkedContract() {
        return linkedContract;
    }

    public String getCounterparty() {
        return counterparty;
    }

    public BigDecimal getIssueRate() {
        return issueRate;
    }

    public BigDecimal getIssueForwardRate() {
        return issueForwardRate;
    }

    public BigDecimal getPlanRate() {
        return planRate;
    }
}
