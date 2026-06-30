package ch.fokusflow.reflection.domain;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.OffsetDateTime;

@Entity @Table(name="reflections")
public class Reflection {
  @Id @GeneratedValue private UUID id;
  @Column(name="focus_block_id", nullable=false) private UUID focusBlockId;
  @Column(name="user_id", nullable=false) private UUID userId;
  private Integer score; private String note;
  @Column(name="created_at") private OffsetDateTime createdAt = OffsetDateTime.now();

  public UUID getId(){return id;} public void setId(UUID id){this.id=id;}
  public UUID getFocusBlockId(){return focusBlockId;} public void setFocusBlockId(UUID v){focusBlockId=v;}
  public UUID getUserId(){return userId;} public void setUserId(UUID u){userId=u;}
  public Integer getScore(){return score;} public void setScore(Integer s){score=s;}
  public String getNote(){return note;} public void setNote(String n){note=n;}
  public OffsetDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(OffsetDateTime c){createdAt=c;}
}
