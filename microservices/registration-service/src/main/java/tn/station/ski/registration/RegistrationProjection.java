package tn.station.ski.registration;

import java.util.ArrayList;
import java.util.List;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

@Component
@ProcessingGroup("registration-projections")
class RegistrationProjection {
    private static final RowMapper<Registration> ROW = (rs, row) -> new Registration(rs.getLong("id"),
            rs.getLong("skier_id"), rs.getLong("course_id"), new IsoWeek(rs.getInt("iso_year"), rs.getInt("iso_week")).toString(), "CONFIRMED");
    private final JdbcTemplate jdbc;

    RegistrationProjection(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @EventHandler
    public void confirmed(RegistrationAggregate.RegistrationConfirmed event) {
        var value = event.registration();
        var week = IsoWeek.parse(value.week());
        jdbc.update("""
                INSERT INTO registration_view (id,skier_id,course_id,iso_year,iso_week) VALUES (?,?,?,?,?)
                ON DUPLICATE KEY UPDATE id=id
                """, value.id(), value.skierId(), value.courseId(), week.year(), week.week());
    }

    @QueryHandler
    public Registration find(ById query) {
        return jdbc.query("SELECT * FROM registration_view WHERE id=?", ROW, query.id())
                .stream().findFirst().orElse(null);
    }

    @QueryHandler
    public Page list(Search query) {
        var where = new StringBuilder(" FROM registration_view WHERE 1=1");
        var parameters = new ArrayList<>();
        if (query.skierId() != null) {
            where.append(" AND skier_id=?");
            parameters.add(query.skierId());
        }
        if (query.courseId() != null) {
            where.append(" AND course_id=?");
            parameters.add(query.courseId());
        }
        if (query.week() != null) {
            var week = IsoWeek.parse(query.week());
            where.append(" AND iso_year=? AND iso_week=?");
            parameters.add(week.year());
            parameters.add(week.week());
        }
        long total = jdbc.queryForObject("SELECT COUNT(*)" + where, Long.class, parameters.toArray());
        parameters.add(query.size());
        parameters.add((long) query.page() * query.size());
        var items = jdbc.query("SELECT *" + where + " ORDER BY id LIMIT ? OFFSET ?", ROW, parameters.toArray());
        return new Page(items, query.page(), query.size(), total);
    }

    @QueryHandler
    public Weeks weeks(ForCourses query) {
        if (query.courseIds().isEmpty()) return new Weeks(List.of());
        var markers = String.join(",", java.util.Collections.nCopies(query.courseIds().size(), "?"));
        var items = jdbc.query("SELECT DISTINCT iso_year,iso_week FROM registration_view WHERE course_id IN (" + markers +
                ") ORDER BY iso_year,iso_week",
                (rs, n) -> new IsoWeek(rs.getInt(1), rs.getInt(2)).toString(), query.courseIds().toArray());
        return new Weeks(items);
    }

    public record ById(long id) {}
    public record Search(Long skierId, Long courseId, String week, int page, int size) {}
    public record ForCourses(List<Long> courseIds) {}
    public record Page(List<Registration> items, int page, int size, long total) {}
    public record Weeks(List<String> weeks) {}
}
