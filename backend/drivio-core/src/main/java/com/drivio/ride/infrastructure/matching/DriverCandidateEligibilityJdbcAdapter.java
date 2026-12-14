package com.drivio.ride.infrastructure.matching;

import com.drivio.ride.application.port.out.DriverCandidateEligibilityQuery;
import com.drivio.ride.domain.model.RideCategory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** PostgreSQL read-side query that evaluates all Redis candidates in one round trip. */
@Repository
public class DriverCandidateEligibilityJdbcAdapter implements DriverCandidateEligibilityQuery {

    private static final String ELIGIBLE_DRIVERS_SQL = """
            SELECT DISTINCT profile.driver_id
            FROM driver_profiles profile
            INNER JOIN driver_vehicles vehicle
                ON vehicle.driver_id = profile.driver_id
            WHERE profile.driver_id IN (:driverIds)
              AND profile.status = 'APPROVED'
              AND profile.is_online = TRUE
              AND profile.license_status = 'VERIFIED'
              AND profile.license_valid_until >= CURRENT_DATE
              AND vehicle.is_active = TRUE
              AND vehicle.category = :category
              AND NOT EXISTS (
                  SELECT 1
                  FROM rides active_ride
                  WHERE active_ride.driver_id = profile.driver_id
                    AND active_ride.status IN ('ACCEPTED', 'DRIVER_ARRIVED', 'IN_PROGRESS')
              )
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public DriverCandidateEligibilityJdbcAdapter(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Set<UUID> findEligibleDriverIds(List<UUID> candidateDriverIds, RideCategory category) {
        if (candidateDriverIds == null || candidateDriverIds.isEmpty()) {
            return Set.of();
        }
        if (category == null) {
            throw new IllegalArgumentException("Ride category is required");
        }

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("driverIds", candidateDriverIds.stream().distinct().toList())
                .addValue("category", category.name());

        return Set.copyOf(jdbcTemplate.queryForList(ELIGIBLE_DRIVERS_SQL, parameters, UUID.class));
    }
}
