package tn.station.ski.registration;

import feign.FeignException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class RegistrationService {
    private final RegistrationStore store;
    private final SkierDirectory skiers;
    private final SchoolDirectory school;
    private final Clock clock;

    RegistrationService(RegistrationStore store, SkierDirectory skiers, SchoolDirectory school, Clock clock) {
        this.store = store;
        this.skiers = skiers;
        this.school = school;
        this.clock = clock;
    }

    Registration draft(long skierId, String week) {
        eligibility(skierId);
        return store.draft(skierId, IsoWeek.parse(week));
    }

    Registration confirm(String key, long skierId, long courseId, String text, Long draftId) {
        var week = IsoWeek.parse(text);
        var fingerprint = fingerprint(skierId + ":" + courseId + ":" + week + ":" + draftId);
        return store.replay(key, fingerprint).orElseGet(() -> {
            var policy = read(() -> school.policy(courseId), "COURSE_NOT_FOUND");
            var skier = eligibility(skierId);
            if (!policy.active() || !skier.active()) {
                throw new RegistrationProblem(HttpStatus.UNPROCESSABLE_ENTITY, "RESOURCE_INACTIVE", "Skieur ou cours inactif");
            }
            return store.confirm(key, fingerprint, skierId, courseId, week, draftId,
                    RegistrationRules.capacity(policy.typeCourse(), skier.ageGroup()));
        });
    }

    Registration confirmDraft(long id, String key, long courseId, String week) {
        var draft = store.row(id);
        return confirm(key, draft.skierId(), courseId, week, id);
    }

    List<Long> instructorCourses(long id, String support) {
        return read(() -> school.courses(id, support), "INSTRUCTOR_NOT_FOUND");
    }

    private SkierDirectory.Eligibility eligibility(long skierId) {
        return read(() -> skiers.eligibility(skierId, LocalDate.now(clock)), "SKIER_NOT_FOUND");
    }

    private <T> T read(Supplier<T> supplier, String notFound) {
        try {
            T result = supplier.get();
            if (result != null) return result;
        } catch (FeignException ex) {
            if (ex.status() == 404) throw new RegistrationProblem(HttpStatus.NOT_FOUND, notFound, "Référence introuvable");
        }
        throw new RegistrationProblem(HttpStatus.SERVICE_UNAVAILABLE, "DIRECTORY_UNAVAILABLE", "Référentiel indisponible");
    }

    static String fingerprint(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
