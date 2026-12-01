package com.drivio.rating.infrastructure.persistence.jpa.entity;

import com.drivio.rating.domain.RatingActor;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ride_ratings")
public class RideRatingJpaEntity {
    @Id private UUID id;
    @Column(name = "ride_id", nullable = false) private UUID rideId;
    @Column(name = "author_id", nullable = false) private UUID authorId;
    @Column(name = "target_id", nullable = false) private UUID targetId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private RatingActor actor;
    @Column(nullable=false) private int score;
    @Column(length=500) private String comment;
    @Column(name="created_at", nullable=false) private Instant createdAt;

    protected RideRatingJpaEntity() {}

    public RideRatingJpaEntity(UUID id, UUID rideId, UUID authorId, UUID targetId,
                               RatingActor actor, int score, String comment, Instant createdAt) {
        this.id=id; this.rideId=rideId; this.authorId=authorId; this.targetId=targetId;
        this.actor=actor; this.score=score; this.comment=comment; this.createdAt=createdAt;
    }

    public UUID getId() { return id; }
    public UUID getRideId() { return rideId; }
    public UUID getAuthorId() { return authorId; }
    public UUID getTargetId() { return targetId; }
    public RatingActor getActor() { return actor; }
    public int getScore() { return score; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
}
