package ch.fokusflow.analytics.domain;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
public class DailyMetricsPK implements Serializable {
  public LocalDate day; public UUID userId;
  public DailyMetricsPK(){}
  public DailyMetricsPK(LocalDate d, UUID u){day=d;userId=u;}
  @Override public boolean equals(Object o){ if(this==o)return true; if(!(o instanceof DailyMetricsPK d)) return false; return Objects.equals(day,d.day)&&Objects.equals(userId,d.userId); }
  @Override public int hashCode(){ return Objects.hash(day,userId); }
}
