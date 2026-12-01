package com.drivio.rating.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RideRatingTest {

    @Test
    void shouldCreateRatingForPassengerOrDriver() {
        RideRating rating = RideRating.create(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                RatingActor.PASSENGER, 5, "Ótima corrida"
        );

        assertThat(rating.score()).isEqualTo(5);
        assertThat(rating.comment()).isEqualTo("Ótima corrida");
    }

    @Test
    void shouldRejectScoreOutsideOneToFive() {
        assertThatThrownBy(() -> RideRating.create(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                RatingActor.DRIVER, 0, null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1 and 5");
    }
}
