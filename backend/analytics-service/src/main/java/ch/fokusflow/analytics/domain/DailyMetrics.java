package ch.fokusflow.analytics.domain;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;
@Entity @Table(name="daily_metrics")
@IdClass(DailyMetricsPK.class)
public class DailyMetrics {
  @Id private LocalDate day;
  @Id @Column(name="user_id") private UUID userId;
  private Integer focusMinutes = 0;
  private Integer blocksDone = 0;
  private Double avgScore;
  private Integer scoreCount = 0;
  public LocalDate getDay(){return day;} public void setDay(LocalDate d){day=d;}
  public UUID getUserId(){return userId;} public void setUserId(UUID u){userId=u;}
  public Integer getFocusMinutes(){return focusMinutes;} public void setFocusMinutes(Integer m){focusMinutes=m;}
  public Integer getBlocksDone(){return blocksDone;} public void setBlocksDone(Integer b){blocksDone=b;}
  public Double getAvgScore(){return avgScore;} public void setAvgScore(Double a){avgScore=a;}
  public Integer getScoreCount(){return scoreCount;} public void setScoreCount(Integer c){scoreCount=c;}
}
