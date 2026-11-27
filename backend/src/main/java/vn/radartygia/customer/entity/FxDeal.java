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
import java.time.LocalDate;

/**
 * giao_dich: a closed deal (Forward / CCS / Spot). {@code obligationRef} = ref_chung_tu (ma_khoan) used to compute the
 * hedged amount of an obligation. Products: FORWARD, CCS, SPOT; customer side: BUY, SELL.
 */
@Entity
@Table(name = "fx_deal")
public class FxDeal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deal_no", nullable = false, length = 40)
    private String dealNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(nullable = false, length = 10)
    private String product;

    @Column(name = "customer_side", nullable = false, length = 10)
    private String customerSide;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(precision = 19, scale = 6)
    private BigDecimal rate;

    @Column(name = "trade_date", nullable = false)
    private LocalDate tradeDate;

    @Column(name = "value_date", nullable = false)
    private LocalDate valueDate;

    @Column(name = "obligation_ref", length = 40)
    private String obligationRef;

    @Column(name = "proposal_ref", length = 40)
    private String proposalRef;

    protected FxDeal() {
        // for JPA
    }

    public FxDeal(String dealNo, Customer customer, String product, String customerSide, String currency,
            BigDecimal amount, BigDecimal rate, LocalDate tradeDate, LocalDate valueDate, String obligationRef,
            String proposalRef) {
        this.dealNo = dealNo;
        this.customer = customer;
        this.product = product;
        this.customerSide = customerSide;
        this.currency = currency;
        this.amount = amount;
        this.rate = rate;
        this.tradeDate = tradeDate;
        this.valueDate = valueDate;
        this.obligationRef = obligationRef;
        this.proposalRef = proposalRef;
    }

    public Long getId() {
        return id;
    }

    public String getDealNo() {
        return dealNo;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getProduct() {
        return product;
    }

    public String getCustomerSide() {
        return customerSide;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public LocalDate getTradeDate() {
        return tradeDate;
    }

    public LocalDate getValueDate() {
        return valueDate;
    }

    public String getObligationRef() {
        return obligationRef;
    }

    public String getProposalRef() {
        return proposalRef;
    }
}
