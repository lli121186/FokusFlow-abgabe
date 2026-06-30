package ch.fokusflow.analytics.kafka;

import ch.fokusflow.analytics.domain.DailyMetrics;
import ch.fokusflow.analytics.repo.DailyMetricsRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

@Component
public class Consumers {

  private static final Logger log = LoggerFactory.getLogger(Consumers.class);

  private final DailyMetricsRepo repo;

  public Consumers(DailyMetricsRepo r) { this.repo = r; }

  @KafkaListener(topics = {"focus.finished", "reflection.created"}, groupId = "analytics")
  public void handle(@Payload Map<String, Object> event) {
    if (event == null) {
      log.warn("Received null analytics event, ignoring");
      return;
    }
    try {
      String type = String.valueOf(event.get("type"));
      UUID userId = UUID.fromString(String.valueOf(event.get("userId")));
      Instant at = Instant.now();
      if (event.containsKey("at")) {
        try { at = Instant.parse(String.valueOf(event.get("at"))); } catch (Exception e) {
          log.warn("Could not parse event timestamp, using current time: {}", e.getMessage());
        }
      }
      LocalDate day = at.atZone(ZoneOffset.UTC).toLocalDate();
      DailyMetrics dm = repo.findById(new ch.fokusflow.analytics.domain.DailyMetricsPK(day, userId))
          .orElseGet(() -> { var n = new DailyMetrics(); n.setDay(day); n.setUserId(userId); return n; });

      if ("focus.finished".equals(type)) {
        dm.setBlocksDone(dm.getBlocksDone() == null ? 1 : dm.getBlocksDone() + 1);
        int focusMinutes = computeFocusMinutes(event);
        dm.setFocusMinutes(dm.getFocusMinutes() == null ? focusMinutes : dm.getFocusMinutes() + focusMinutes);
        repo.save(dm);
      } else if ("reflection.created".equals(type)) {
        Object scoreObj = event.get("score");
        if (scoreObj == null) {
          log.warn("Reflection event without score ignored for average");
          return;
        }
        double score = Double.parseDouble(String.valueOf(scoreObj));
        int previousCount = dm.getScoreCount() == null ? 0 : dm.getScoreCount();
        double previousAverage = dm.getAvgScore() == null ? 0.0 : dm.getAvgScore();
        double newAverage = ((previousAverage * previousCount) + score) / (previousCount + 1);
        dm.setAvgScore(newAverage);
        dm.setScoreCount(previousCount + 1);
        repo.save(dm);
      }
    } catch (Exception e) {
      log.error("Failed to process analytics event: {}", e.getMessage(), e);
    }
  }

  private int computeFocusMinutes(Map<String, Object> event) {
    try {
      Map<?, ?> data = event.get("data") instanceof Map<?, ?> d ? d : event;
      Object startAtObj = data.get("startAt");
      Object endAtObj = data.get("endAt");
      if (startAtObj != null && endAtObj != null) {
        OffsetDateTime startAt = OffsetDateTime.parse(startAtObj.toString());
        OffsetDateTime endAt = OffsetDateTime.parse(endAtObj.toString());
        int minutes = (int) Duration.between(startAt, endAt).toMinutes();
        return Math.max(0, minutes);
      }
    } catch (Exception e) {
      log.warn("Could not compute focus duration from event data, using 0 min: {}", e.getMessage());
    }
    return 0;
  }
}
