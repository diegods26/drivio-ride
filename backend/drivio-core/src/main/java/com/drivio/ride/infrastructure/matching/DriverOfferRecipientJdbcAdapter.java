package com.drivio.ride.infrastructure.matching;

import com.drivio.ride.application.port.out.DriverOfferRecipientQuery;
import com.drivio.ride.domain.model.RideCategory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Resolves an eligible, currently online driver's JWT subject in one database round trip. */
@Repository
public class DriverOfferRecipientJdbcAdapter implements DriverOfferRecipientQuery {

    private static final String ELIGIBLE_RECIPIENT_SQL = """
            SELECT DISTINCT account.email
            FROM users account
            INNER JOIN driver_profiles profile
                ON profile.driver_id = account.id
            INNER JOIN driver_vehicles vehicle
                ON vehicle.driver_id = profile.driver_id
            WHERE account.id = :driverId
              AND account.role = 'DRIVER'
              AND account.is_active = TRUE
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
            LIMIT 1
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public DriverOfferRecipientJdbcAdapter(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<String> findEligiblePrincipal(UUID driverId, RideCategory category) {
        if (driverId == null) throw new IllegalArgumentException("Driver id is required");
        if (category == null) throw new IllegalArgumentException("Ride category is required");

        List<String> principals = jdbcTemplate.queryForList(
                ELIGIBLE_RECIPIENT_SQL,
                new MapSqlParameterSource()
                        .addValue("driverId", driverId)
                        .addValue("category", category.name()),
                String.class
        );
        return principals.stream().findFirst();
    }
}
