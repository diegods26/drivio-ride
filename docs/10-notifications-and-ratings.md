# Notifications and Ratings

## Scope

Phase 9 adds persistent in-app notifications and bilateral ride ratings.
Notifications are private to their recipient. Ratings are private to ride
participants and use completed rides as the only valid rating context.

## Notifications

Notification types include ride offered/accepted/completed and payment
succeeded/failed events. Each notification has an unread/read state and an
optional ride reference.

- `GET /api/v1/notifications` lists the authenticated user's notifications.
- `PUT /api/v1/notifications/{notificationId}/read` marks only an owned
  notification as read.

Unread notifications cannot have a read timestamp; read notifications require
one. The recipient cannot be changed after creation.

## Ratings

A participant may rate the other participant once after a ride reaches
`COMPLETED`:

- passenger rates assigned driver;
- driver rates passenger owner.

Rules:

- score must be from 1 through 5;
- comment is optional and limited to 500 characters;
- one rating per `(rideId, authorId)` is allowed;
- only the target participant can list their received ratings.

Endpoints:

- `POST /api/v1/ratings/rides/{rideId}` creates a bilateral rating.
- `GET /api/v1/ratings/users/{targetId}` lists ratings received by the target.

## Persistence

Flyway migration V7 creates `notifications` and `ride_ratings`.

- notification read state is database-constrained;
- ride ratings enforce the author/rating uniqueness constraint;
- rating score and actor values are database-constrained;
- notification and rating user references use PostgreSQL foreign keys.
