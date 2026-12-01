CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    recipient_id UUID NOT NULL,
    notification_type VARCHAR(30) NOT NULL,
    title VARCHAR(120) NOT NULL,
    body VARCHAR(500) NOT NULL,
    ride_id UUID,
    status VARCHAR(10) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    read_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_id) REFERENCES users (id),
    CONSTRAINT fk_notifications_ride FOREIGN KEY (ride_id) REFERENCES rides (id),
    CONSTRAINT ck_notifications_status CHECK (status IN ('UNREAD', 'READ')),
    CONSTRAINT ck_notifications_read_state CHECK (
        (status = 'UNREAD' AND read_at IS NULL)
        OR (status = 'READ' AND read_at IS NOT NULL)
    )
);

CREATE INDEX ix_notifications_recipient_created
    ON notifications (recipient_id, created_at DESC);

CREATE TABLE ride_ratings (
    id UUID PRIMARY KEY,
    ride_id UUID NOT NULL,
    author_id UUID NOT NULL,
    target_id UUID NOT NULL,
    actor VARCHAR(10) NOT NULL,
    score INTEGER NOT NULL,
    comment VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_ratings_ride FOREIGN KEY (ride_id) REFERENCES rides (id),
    CONSTRAINT fk_ratings_author FOREIGN KEY (author_id) REFERENCES users (id),
    CONSTRAINT fk_ratings_target FOREIGN KEY (target_id) REFERENCES users (id),
    CONSTRAINT ck_ratings_actor CHECK (actor IN ('PASSENGER', 'DRIVER')),
    CONSTRAINT ck_ratings_score CHECK (score BETWEEN 1 AND 5)
);

CREATE UNIQUE INDEX uk_ratings_ride_author
    ON ride_ratings (ride_id, author_id);
CREATE INDEX ix_ratings_target_created
    ON ride_ratings (target_id, created_at DESC);
