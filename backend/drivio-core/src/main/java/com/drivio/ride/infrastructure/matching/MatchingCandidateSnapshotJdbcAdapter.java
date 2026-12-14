package com.drivio.ride.infrastructure.matching;

import com.drivio.ride.application.port.out.MatchingCandidateSnapshotRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** PostgreSQL adapter for immutable, proximity-ordered matching candidate snapshots. */
@Repository
public class MatchingCandidateSnapshotJdbcAdapter implements MatchingCandidateSnapshotRepository {

    private static final String INSERT_SNAPSHOT_SQL = """
            INSERT INTO matching_round_candidate_snapshots (matching_round_id, candidate_count)
            VALUES (?, ?)
            ON CONFLICT (matching_round_id) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;

    public MatchingCandidateSnapshotJdbcAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(UUID matchingRoundId) {
        if (matchingRoundId == null) throw new IllegalArgumentException("Matching round id is required");
        Boolean exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM matching_round_candidate_snapshots WHERE matching_round_id = ?)",
                Boolean.class, matchingRoundId);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    @Transactional
    public boolean createIfAbsent(UUID matchingRoundId, List<UUID> orderedDriverIds) {
        if (matchingRoundId == null) throw new IllegalArgumentException("Matching round id is required");
        if (orderedDriverIds == null) throw new IllegalArgumentException("Candidate ids are required");
        List<UUID> candidates = List.copyOf(orderedDriverIds).stream().distinct().toList();
        int inserted = jdbcTemplate.update(INSERT_SNAPSHOT_SQL, matchingRoundId, candidates.size());
        if (inserted == 0) return false;

        if (!candidates.isEmpty()) {
            jdbcTemplate.batchUpdate("""
                    INSERT INTO matching_round_candidates (matching_round_id, candidate_position, driver_id)
                    VALUES (?, ?, ?)
                    """, new org.springframework.jdbc.core.BatchPreparedStatementSetter() {
                @Override
                public void setValues(java.sql.PreparedStatement statement, int position)
                        throws java.sql.SQLException {
                    statement.setObject(1, matchingRoundId);
                    statement.setInt(2, position);
                    statement.setObject(3, candidates.get(position));
                }

                @Override
                public int getBatchSize() {
                    return candidates.size();
                }
            });
        }
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findPage(UUID matchingRoundId, int offset, int limit) {
        if (matchingRoundId == null) throw new IllegalArgumentException("Matching round id is required");
        if (offset < 0 || limit < 1) throw new IllegalArgumentException("Invalid candidate snapshot page");
        return jdbcTemplate.query("""
                SELECT driver_id
                  FROM matching_round_candidates
                 WHERE matching_round_id = ?
                   AND candidate_position >= ?
                 ORDER BY candidate_position ASC
                 LIMIT ?
                """, (resultSet, rowNumber) -> resultSet.getObject("driver_id", UUID.class),
                matchingRoundId, offset, limit);
    }
}
