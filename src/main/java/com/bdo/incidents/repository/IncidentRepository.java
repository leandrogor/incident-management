package com.bdo.incidents.repository;

import com.bdo.incidents.model.Incident;
import com.bdo.incidents.model.IncidentPriority;
import com.bdo.incidents.model.IncidentStatus;
import com.bdo.incidents.model.User;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.Optional;

@Repository
public class IncidentRepository {

    private static final String STATUS_FIELD = "status";

    private static final String BASE_SELECT = """
            SELECT i.id,
                   i.title,
                   i.description,
                   i.priority,
                   i.status,
                   i.created_at,
                   u.id AS user_id,
                   u.name AS user_name,
                   u.email AS user_email
            FROM incidents i
            LEFT JOIN users u ON i.assigned_user_id = u.id
            """;

    private final JdbcClient jdbcClient;

    public IncidentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<Incident> findAll() {
        String sql = BASE_SELECT + " ORDER BY i.created_at DESC, i.id DESC";
        return jdbcClient.sql(sql)
                .query(IncidentRepository::mapIncident)
                .list();
    }

    public List<Incident> findByStatus(IncidentStatus status) {
        String sql = BASE_SELECT + " WHERE i.status = :status ORDER BY i.created_at DESC, i.id DESC";
        return jdbcClient.sql(sql)
                .param(STATUS_FIELD, status.name())
                .query(IncidentRepository::mapIncident)
                .list();
    }

    public Optional<Incident> findById(Long id) {
        String sql = BASE_SELECT + " WHERE i.id = :id";
        return jdbcClient.sql(sql)
                .param("id", id)
                .query(IncidentRepository::mapIncident)
                .optional();
    }

    public Incident save(Incident incident) {
        String sql = """
                INSERT INTO incidents (title, description, priority, status, created_at, assigned_user_id)
                VALUES (:title, :description, :priority, :status, :createdAt, :assignedUserId)
                """;

        Long assignedUserId = incident.assignedUser() != null ? incident.assignedUser().id() : null;
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcClient.sql(sql)
                .param("title", incident.title())
                .param("description", incident.description(), Types.VARCHAR)
                .param("priority", incident.priority().name())
                .param(STATUS_FIELD, incident.status().name())
                .param("createdAt", Timestamp.valueOf(incident.createdAt()))
                .param("assignedUserId", assignedUserId, Types.BIGINT)
                .update(keyHolder, "id");

        Number generatedKey = keyHolder.getKey();
        Long generatedId = generatedKey != null ? generatedKey.longValue() : null;

        return new Incident(
                generatedId,
                incident.title(),
                incident.description(),
                incident.priority(),
                incident.status(),
                incident.createdAt(),
                incident.assignedUser()
        );
    }

    public int updateStatus(Long id, IncidentStatus status) {
        String sql = """
                UPDATE incidents
                SET status = :status
                WHERE id = :id
                """;
        return jdbcClient.sql(sql)
                .param(STATUS_FIELD, status.name())
                .param("id", id)
                .update();
    }

    private static Incident mapIncident(ResultSet rs, int rowNum) throws SQLException {
        long userId = rs.getLong("user_id");
        User assignedUser = rs.wasNull()
                ? null
                : new User(userId, rs.getString("user_name"), rs.getString("user_email"));

        return new Incident(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("description"),
                IncidentPriority.valueOf(rs.getString("priority")),
                IncidentStatus.valueOf(rs.getString(STATUS_FIELD)),
                rs.getTimestamp("created_at").toLocalDateTime(),
                assignedUser
        );
    }
}
