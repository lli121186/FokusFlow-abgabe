package ch.fokusflow.preferences.domain;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;
import java.util.UUID;

@Entity @Table(name="preferences")
public class Preferences implements Persistable<UUID> {
  @Id @Column(name="user_id") private UUID userId;

  @Transient
  private boolean newRecord = true;

  @PostLoad
  void onLoad() { this.newRecord = false; }

  @Override public UUID getId() { return userId; }
  @Override public boolean isNew() { return newRecord; }
  @Column(name="name") private String name;
  @Column(name="email") private String email;
  @Column(name="language") private String language = "de";
  @Column(name="theme") private String theme = "light";
  @Column(name="notifications_enabled") private Boolean notificationsEnabled = true;
  @Column(name="timezone") private String timezone;
  @Column(name="notify_email") private String notifyEmail;
  @Column(name="push_token") private String pushToken;
  @Column(columnDefinition = "jsonb", name="quiet_hours")
  @JdbcTypeCode(SqlTypes.JSON)
  private String quietHours;
  @Column(columnDefinition = "jsonb", name="notifications")
  @JdbcTypeCode(SqlTypes.JSON)
  private String notifications;

  public UUID getUserId(){return userId;} public void setUserId(UUID u){userId=u;}
  public String getName(){return name;} public void setName(String n){name=n;}
  public String getEmail(){return email;} public void setEmail(String e){email=e;}
  public String getLanguage(){return language;} public void setLanguage(String l){language=l;}
  public String getTheme(){return theme;} public void setTheme(String t){theme=t;}
  public Boolean getNotificationsEnabled(){return notificationsEnabled;} public void setNotificationsEnabled(Boolean n){notificationsEnabled=n;}
  public String getTimezone(){return timezone;} public void setTimezone(String t){timezone=t;}
  public String getNotifyEmail(){return notifyEmail;} public void setNotifyEmail(String e){notifyEmail=e;}
  public String getPushToken(){return pushToken;} public void setPushToken(String p){pushToken=p;}
  public String getQuietHours(){return quietHours;} public void setQuietHours(String q){quietHours=q;}
  public String getNotifications(){return notifications;} public void setNotifications(String n){notifications=n;}
}
