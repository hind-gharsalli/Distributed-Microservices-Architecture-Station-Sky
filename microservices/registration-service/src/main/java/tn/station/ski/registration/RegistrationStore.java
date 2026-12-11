package tn.station.ski.registration;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class RegistrationStore {
    private final JdbcTemplate jdbc;

    RegistrationStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Optional<Registration> replay(String key, String fingerprint) {
        return previous(key, fingerprint, false);
    }

    @Transactional
    public Registration draft(long skierId, IsoWeek week) {
        return insert(skierId, null, week, "DRAFT");
    }

    @Transactional(readOnly = true)
    public Registration row(long id) {
        return jdbc.query("SELECT * FROM registration WHERE id=?", (rs, index) -> {
            int year = rs.getInt("iso_year");
            return new Registration(rs.getLong("id"), rs.getLong("skier_id"), rs.getObject("course_id", Long.class),
                    year == 0 ? null : new IsoWeek(year, rs.getInt("iso_week")).toString(), rs.getString("state"));
        }, id).stream().findFirst().orElseThrow(() -> new RegistrationProblem(HttpStatus.NOT_FOUND, "REGISTRATION_NOT_FOUND",
                "Inscription introuvable"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Registration confirm(String key, String fingerprint, long skierId, long courseId, IsoWeek week, Long draftId, int capacity) {
        jdbc.update("INSERT INTO registration_command(command_key,fingerprint) VALUES (?,?) ON DUPLICATE KEY UPDATE command_key=command_key",
                key, fingerprint);
        var replay = previous(key, fingerprint, true);
        if (replay.isPresent()) return replay.get();
        jdbc.update("INSERT INTO session_capacity VALUES (?,?,?) ON DUPLICATE KEY UPDATE course_id=course_id",
                courseId, week.year(), week.week());
        long duplicate = jdbc.queryForObject("""
                SELECT COUNT(*) FROM registration WHERE skier_id=? AND course_id=? AND iso_year=? AND iso_week=? AND state='CONFIRMED'
                """, Long.class, skierId, courseId, week.year(), week.week());
        if (duplicate != 0) throw new RegistrationProblem(HttpStatus.CONFLICT, "REGISTRATION_DUPLICATE", "Skieur déjà inscrit à ce cours cette semaine");
        if (capacity != Integer.MAX_VALUE) {
            long occupied = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM registration WHERE course_id=? AND iso_year=? AND iso_week=? AND state='CONFIRMED'
                    """, Long.class, courseId, week.year(), week.week());
            if (occupied >= capacity) throw new RegistrationProblem(HttpStatus.CONFLICT, "COURSE_FULL", "Le cours collectif est complet");
        }
        Registration confirmed;
        if (draftId == null) {
            confirmed = insert(skierId, courseId, week, "CONFIRMED");
        } else {
            int changed = jdbc.update("""
                    UPDATE registration SET state='CONFIRMED', course_id=?, iso_year=?, iso_week=?
                    WHERE id=? AND skier_id=? AND state='DRAFT'
                    """, courseId, week.year(), week.week(), draftId, skierId);
            if (changed == 0) throw new RegistrationProblem(HttpStatus.CONFLICT, "DRAFT_ALREADY_CONFIRMED", "Brouillon déjà confirmé");
            confirmed = new Registration(draftId, skierId, courseId, week.toString(), "CONFIRMED");
        }
        jdbc.update("UPDATE registration_command SET registration_id=? WHERE command_key=?", confirmed.id(), key);
        jdbc.update("INSERT INTO registration_outbox VALUES (?)", confirmed.id());
        return confirmed;
    }

    private Optional<Registration> previous(String key, String fingerprint, boolean lock) {
        var sql = "SELECT fingerprint,registration_id FROM registration_command WHERE command_key=?" + (lock ? " FOR UPDATE" : "");
        var rows = jdbc.query(sql, (rs, n) -> {
            if (!fingerprint.equals(rs.getString(1))) {
                throw new RegistrationProblem(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED", "Clé déjà utilisée pour une autre demande");
            }
            return rs.getObject(2, Long.class);
        }, key);
        return rows.isEmpty() ? Optional.empty() : Optional.ofNullable(rows.getFirst()).map(this::row);
    }

    private Registration insert(long skierId, Long courseId, IsoWeek week, String state) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO registration(skier_id,course_id,iso_year,iso_week,state) VALUES (?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, skierId);
            statement.setObject(2, courseId);
            statement.setInt(3, week.year());
            statement.setInt(4, week.week());
            statement.setString(5, state);
            return statement;
        }, keys);
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        return new Registration(id, skierId, courseId, week.toString(), state);
    }
}
