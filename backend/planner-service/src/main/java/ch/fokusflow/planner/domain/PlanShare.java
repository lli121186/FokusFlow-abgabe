package ch.fokusflow.planner.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "plan_shares")
@IdClass(PlanShare.PlanShareId.class)
public class PlanShare {

    @Id
    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private ShareRole role;

    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }

    public UUID getPlanId() { return planId; }
    public void setPlanId(UUID planId) { this.planId = planId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public ShareRole getRole() { return role; }
    public void setRole(ShareRole role) { this.role = role; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    public static class PlanShareId implements Serializable {
        private UUID planId;
        private UUID userId;
        public PlanShareId() {}
        public PlanShareId(UUID planId, UUID userId) { this.planId = planId; this.userId = userId; }
        public UUID getPlanId() { return planId; }
        public void setPlanId(UUID planId) { this.planId = planId; }
        public UUID getUserId() { return userId; }
        public void setUserId(UUID userId) { this.userId = userId; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof PlanShareId)) return false;
            PlanShareId that = (PlanShareId) o;
            return Objects.equals(planId, that.planId) && Objects.equals(userId, that.userId);
        }
        @Override public int hashCode() { return Objects.hash(planId, userId); }
    }
}
