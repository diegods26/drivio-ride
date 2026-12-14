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

class DriverCandidateEligibilityJdbcAdapterTest {

    private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    private final DriverCandidateEligibilityJdbcAdapter query = new DriverCandidateEligibilityJdbcAdapter(jdbc);

    @Test
    void shouldReturnEligibleIdsUsingSingleBatchQueryAndAllEligibilityRules() {
        UUID driverId = UUID.randomUUID();
        when(jdbc.queryForList(anyString(), any(MapSqlParameterSource.class), eq(UUID.class)))
                .thenReturn(List.of(driverId));

        assertThat(query.findEligibleDriverIds(List.of(driverId), RideCategory.COMFORT))
                .containsExactly(driverId);

        var sql = org.mockito.ArgumentCaptor.forClass(String.class);
        var parameters = org.mockito.ArgumentCaptor.forClass(MapSqlParameterSource.class);
        verify(jdbc).queryForList(sql.capture(), parameters.capture(), eq(UUID.class));
        assertThat(sql.getValue())
                .contains("profile.status = 'APPROVED'")
                .contains("profile.is_online = TRUE")
                .contains("profile.license_status = 'VERIFIED'")
                .contains("profile.license_valid_until >= CURRENT_DATE")
                .contains("vehicle.is_active = TRUE")
                .contains("vehicle.category = :category")
                .contains("NOT EXISTS")
                .contains("'ACCEPTED', 'DRIVER_ARRIVED', 'IN_PROGRESS'");
        assertThat(parameters.getValue().getValue("driverIds")).isEqualTo(List.of(driverId));
        assertThat(parameters.getValue().getValue("category")).isEqualTo("COMFORT");
    }

    @Test
    void shouldSkipDatabaseWhenThereAreNoCandidates() {
        assertThat(query.findEligibleDriverIds(List.of(), RideCategory.STANDARD)).isEmpty();
        verifyNoInteractions(jdbc);
    }
}
