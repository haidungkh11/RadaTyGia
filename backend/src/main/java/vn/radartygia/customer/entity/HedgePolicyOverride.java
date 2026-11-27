package vn.radartygia.customer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** chinh_sach: customer-specific hedge ratios (%) replacing the default 30 / 60 / 90. Keyed by customer id. */
@Entity
@Table(name = "hedge_policy")
public class HedgePolicyOverride {

    @Id
    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "pct_180", nullable = false, precision = 5, scale = 2)
    private BigDecimal pct180;

    @Column(name = "pct_90", nullable = false, precision = 5, scale = 2)
    private BigDecimal pct90;

    @Column(name = "pct_30", nullable = false, precision = 5, scale = 2)
    private BigDecimal pct30;

    @Column(name = "plan_rate", precision = 19, scale = 6)
    private BigDecimal planRate;

    protected HedgePolicyOverride() {
        // for JPA
    }

    public HedgePolicyOverride(Long customerId, BigDecimal pct180, BigDecimal pct90, BigDecimal pct30,
            BigDecimal planRate) {
        this.customerId = customerId;
        this.pct180 = pct180;
        this.pct90 = pct90;
        this.pct30 = pct30;
        this.planRate = planRate;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public BigDecimal getPct180() {
        return pct180;
    }

    public BigDecimal getPct90() {
        return pct90;
    }

    public BigDecimal getPct30() {
        return pct30;
    }

    public BigDecimal getPlanRate() {
        return planRate;
    }
}
