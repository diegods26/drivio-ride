package com.drivio.ride.infrastructure.matching;

import com.drivio.ride.domain.model.RideCategory;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DriverOfferRecipientJdbcAdapterTest {

    private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    private final DriverOfferRecipientJdbcAdapter query = new DriverOfferRecipientJdbcAdapter(jdbc);

    @Test
    void shouldResolveOnlyAnActiveOnlineAndEligibleDriverPrincipalInOneQuery() {
        UUID driverId = UUID.randomUUID();
        when(jdbc.queryForList(anyString(), any(MapSqlParameterSource.class), eq(String.class)))
                .thenReturn(List.of("driver@example.com"));

        assertThat(query.findEligiblePrincipal(driverId, RideCategory.PREMIUM))
                .contains("driver@example.com");

        var sql = org.mockito.ArgumentCaptor.forClass(String.class);
        var parameters = org.mockito.ArgumentCaptor.forClass(MapSqlParameterSource.class);
        verify(jdbc).queryForList(sql.capture(), parameters.capture(), eq(String.class));
        assertThat(sql.getValue())
                .contains("account.role = 'DRIVER'")
                .contains("account.is_active = TRUE")
                .contains("profile.status = 'APPROVED'")
                .contains("profile.is_online = TRUE")
                .contains("profile.license_status = 'VERIFIED'")
                .contains("profile.license_valid_until >= CURRENT_DATE")
                .contains("vehicle.is_active = TRUE")
                .contains("vehicle.category = :category")
                .contains("NOT EXISTS");
        assertThat(parameters.getValue().getValue("driverId")).isEqualTo(driverId);
        assertThat(parameters.getValue().getValue("category")).isEqualTo("PREMIUM");
    }

    @Test
    void shouldReturnEmptyWhenDriverIsNotEligible() {
        when(jdbc.queryForList(anyString(), any(MapSqlParameterSource.class), eq(String.class)))
                .thenReturn(List.of());

        assertThat(query.findEligiblePrincipal(UUID.randomUUID(), RideCategory.STANDARD)).isEmpty();
    }
}
