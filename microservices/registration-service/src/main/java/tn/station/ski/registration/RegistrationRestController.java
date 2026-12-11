package tn.station.ski.registration;

import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@OpenAPIDefinition(info = @Info(title = "Station Ski — Inscriptions", version = "v1"), servers = @Server(url = "/"))
@RestController
class RegistrationRestController {
    private static final String KEY = "Idempotency-Key";
    private static final String REGISTRATIONS = "/api/v1/registrations";
    private static final String DRAFTS = "/api/v1/registration-drafts";

    private final RegistrationService service;
    private final QueryGateway queries;

    RegistrationRestController(RegistrationService service, QueryGateway queries) {
        this.service = service;
        this.queries = queries;
    }

    @PostMapping(REGISTRATIONS)
    ResponseEntity<Registration> confirm(@RequestHeader(KEY) @NotBlank @Size(max = 128) String key,
                                         @Valid @RequestBody Request request) {
        return created(service.confirm("create:" + hashKey(key), request.skierId(), request.courseId(), request.week(), null));
    }

    @PostMapping(DRAFTS)
    ResponseEntity<Registration> draft(@Valid @RequestBody Draft request) {
        var created = service.draft(request.skierId(), request.week());
        return ResponseEntity.created(URI.create(DRAFTS + "/" + created.id())).body(created);
    }

    @PutMapping(DRAFTS + "/{id}/confirmation")
    ResponseEntity<Registration> confirmDraft(@PathVariable @Positive long id,
            @RequestHeader(KEY) @NotBlank @Size(max = 128) String key, @Valid @RequestBody Confirmation request) {
        return created(service.confirmDraft(id, "draft:" + hashKey(key), request.courseId(), request.week()));
    }

    @GetMapping(REGISTRATIONS + "/{id}")
    CompletableFuture<ResponseEntity<Registration>> byId(@PathVariable @Positive long id) {
        return queries.query(new RegistrationProjection.ById(id), Registration.class).orTimeout(4, TimeUnit.SECONDS)
                .thenApply(ResponseEntity::ofNullable);
    }

    @GetMapping(REGISTRATIONS)
    CompletableFuture<RegistrationProjection.Page> list(@RequestParam(required = false) @Positive Long skierId,
            @RequestParam(required = false) @Positive Long courseId, @RequestParam(required = false) String week,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        if (week != null) IsoWeek.parse(week);
        return queries.query(new RegistrationProjection.Search(skierId, courseId, week, page, size),
                RegistrationProjection.Page.class).orTimeout(4, TimeUnit.SECONDS);
    }

    @GetMapping("/api/v1/instructors/{id}/registration-weeks")
    CompletableFuture<RegistrationProjection.Weeks> weeks(@PathVariable @Positive long id,
            @RequestParam @Pattern(regexp = "SKI|SNOWBOARD") String support) {
        return queries.query(new RegistrationProjection.ForCourses(service.instructorCourses(id, support)),
                RegistrationProjection.Weeks.class).orTimeout(4, TimeUnit.SECONDS);
    }

    private static String hashKey(String key) {
        return RegistrationService.fingerprint(key);
    }

    private ResponseEntity<Registration> created(Registration value) {
        return ResponseEntity.created(URI.create(REGISTRATIONS + "/" + value.id())).body(value);
    }

    record Request(@NotNull @Positive Long skierId, @NotNull @Positive Long courseId, @NotBlank String week) {}
    record Draft(@NotNull @Positive Long skierId, @NotBlank String week) {}
    record Confirmation(@NotNull @Positive Long courseId, @NotBlank String week) {}
}
