package ch.fokusflow.planner.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "plans")
public class Plan {
  @Id @GeneratedValue private UUID id;
  @Column(name="user_id", nullable=false) private UUID userId;
  @Column(name="workspace_id", nullable=false, length=64) private String workspaceId = "personal";
  @Column(name="week_start", nullable=false) private LocalDate weekStart;
  @Column(nullable=false) private String title;

  public UUID getId() { return id; }
  public UUID getUserId() { return userId; }
  public void setUserId(UUID userId) { this.userId = userId; }
  public String getWorkspaceId() { return workspaceId; }
  public void setWorkspaceId(String workspaceId) { this.workspaceId = workspaceId; }
  public LocalDate getWeekStart() { return weekStart; }
  public void setWeekStart(LocalDate weekStart) { this.weekStart = weekStart; }
  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }
}
