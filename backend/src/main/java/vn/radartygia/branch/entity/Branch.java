package vn.radartygia.branch.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** Chi nhánh (table {@code branch}). {@code code} = ma_cn, unique, upper case. */
@Entity
@Table(name = "branch")
@EntityListeners(AuditingEntityListener.class)
public class Branch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Region region;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private BranchStatus status = BranchStatus.ACTIVE;

    @CreatedDate
    @Column(name = "created_time", nullable = false, updatable = false)
    private Instant createdTime;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false, length = 50)
    private String createdBy;

    @LastModifiedDate
    @Column(name = "modified_time", nullable = false)
    private Instant modifiedTime;

    @LastModifiedBy
    @Column(name = "modified_by", nullable = false, length = 50)
    private String modifiedBy;

    @Version
    @Column(nullable = false)
    private long version;

    protected Branch() {
        // for JPA
    }

    public Branch(String code, String name, Region region, BranchStatus status) {
        update(code, name, region, status);
    }

    public final void update(String code, String name, Region region, BranchStatus status) {
        this.code = code;
        this.name = name;
        this.region = region;
        this.status = status;
    }

    public boolean isActive() {
        return status == BranchStatus.ACTIVE;
    }

    /** Short summary for the audit log. */
    public String summary() {
        return code + " — " + name + " (" + status + (region == null ? "" : ", " + region) + ")";
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public Region getRegion() {
        return region;
    }

    public BranchStatus getStatus() {
        return status;
    }

    public Instant getModifiedTime() {
        return modifiedTime;
    }

    public String getModifiedBy() {
        return modifiedBy;
    }

    public long getVersion() {
        return version;
    }
}
