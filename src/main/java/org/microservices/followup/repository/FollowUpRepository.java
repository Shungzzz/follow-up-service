package org.microservices.followup.repository;

import org.microservices.followup.dto.CreateFollowUpRequest;
import org.microservices.followup.model.FollowUpTask;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class FollowUpRepository {

    private final JdbcTemplate jdbcTemplate;

    public FollowUpRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<FollowUpTask> findAll(){

        String sql= """
                SELECT task_id,
                       customer_id,
                       reason,
                       severity,
                       recommended_action,
                       stats AS status,
                       cerated_at AS created_at,
                       updated_at
                FROM follow_up_tasks
                ORDER BY task_id DESC
                LIMIT 10
                """;

        return jdbcTemplate.query(
                sql,
                this::mapFollowUpTask
        );
    }

    public Optional<FollowUpTask> findById(Integer taskId){

        String sql= """
                SELECT task_id,
                       customer_id,
                       reason,
                       severity,
                       recommended_action,
                       stats AS status,
                       cerated_at AS created_at,
                       updated_at
                FROM follow_up_tasks
                WHERE task_id= ?
                """;

        List<FollowUpTask> tasks= jdbcTemplate.query(
                sql,
                this::mapFollowUpTask,
                taskId
        );

        return tasks.stream().findFirst();
    }

    public Integer insert(CreateFollowUpRequest request, String normalizedSeverity, String idempotencyKey){

        String sql= """
                INSERT INTO follow_up_tasks
                    (customer_id,
                     reason,
                     severity,
                     recommended_action,
                     stats,
                     idempotency_key)
                VALUES(?, ?, ?, ?, ?, ?)
                """;

        KeyHolder keyHolder= new GeneratedKeyHolder();

        jdbcTemplate.update(con -> {
            PreparedStatement ps=
                    con.prepareStatement(
                            sql,
                            Statement.RETURN_GENERATED_KEYS
                    );

            ps.setLong(1, request.customerId());
            ps.setString(2, request.reason().trim());
            ps.setString(3, normalizedSeverity);
            ps.setString(4, request.recommendedAction().trim());
            ps.setString(5, "PENDING");
            ps.setString(6, idempotencyKey);

            return ps;
        }, keyHolder);

        Number generatedId= keyHolder.getKey();

        if (generatedId == null){
            throw new IllegalStateException(
                    "Unable to retrieve generated task ID"
            );
        }

        return generatedId.intValue();
    }

    public int updateStatus(long taskId, String currentStatus, String newStatus){

        String sql= """
                    UPDATE follow_up_tasks
                    SET
                        stats = ?,
                        updated_at= CURRENT_TIMESTAMP
                    WHERE task_id = ?
                    AND stats = ?
                """;

        return jdbcTemplate.update(
                sql,
                newStatus,
                taskId,
                currentStatus
        );
    }

    public Optional<FollowUpTask> findByIdempotencyKey(String idempotencyKey){

        String sql= """
                SELECT task_id,
                       customer_id,
                       reason,
                       severity,
                       recommended_action,
                       stats AS status,
                       cerated_at AS created_at,
                       updated_at
                FROM follow_up_tasks
                WHERE idempotency_key = ?
                FOR SHARE
                """;

        List<FollowUpTask> tasks = jdbcTemplate.query(
                sql,
                this::mapFollowUpTask,
                idempotencyKey
        );

        return tasks.stream().findFirst();
    }

    private FollowUpTask mapFollowUpTask(ResultSet resultSet, int rowNum) throws SQLException {

        Timestamp createdAt= resultSet.getTimestamp("created_at");

        Timestamp updatedAt= resultSet.getTimestamp("updated_at");

        return new FollowUpTask(
                resultSet.getInt("task_id"),
                resultSet.getLong("customer_id"),
                resultSet.getString("reason"),
                resultSet.getString("severity"),
                resultSet.getString("recommended_action"),
                resultSet.getString("status"),
                createdAt == null
                        ? null
                        : createdAt.toLocalDateTime(),
                updatedAt == null
                        ? null
                        : updatedAt.toLocalDateTime()

        );
    }
}
