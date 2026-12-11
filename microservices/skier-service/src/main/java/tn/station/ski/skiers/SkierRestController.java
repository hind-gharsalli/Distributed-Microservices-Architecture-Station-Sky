package tn.station.ski.skiers;

import java.net.URI;
import java.time.LocalDate;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@OpenAPIDefinition(info = @Info(title = "Station Ski — Skieurs et abonnements", version = "v1"), servers = @Server(url = "/"))
@RestController
class SkierRestController {
    private static final String PATH = "/api/v1/skiers";
    private final SkierServicesImpl skiers;
    private final PisteCatalogue pistes;

    SkierRestController(SkierServicesImpl skiers, PisteCatalogue pistes) {
        this.skiers = skiers;
        this.pistes = pistes;
    }

    @PostMapping(PATH)
    ResponseEntity<SkierResponse> addSkier(@Valid @RequestBody SkierDTO input) {
        var skier = skiers.addSkier(input);
        return ResponseEntity.created(URI.create(PATH + "/" + skier.id())).body(skier);
    }

    @GetMapping(PATH + "/{id}")
    SkierResponse getById(@PathVariable @Positive long id) {
        return skiers.retrieveSkier(id);
    }

    @GetMapping(PATH)
    PageResponse<SkierResponse> getAllSkiers(@RequestParam(required = false) TypeSubscription subscriptionType,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(skiers.retrieveAllSkiers(subscriptionType, PageRequest.of(page, size, Sort.by("numSkier"))));
    }

    @PutMapping(PATH + "/{id}/subscription")
    ResponseEntity<Void> assignToSubscription(@PathVariable @Positive long id, @Valid @RequestBody SubscriptionLink link) {
        skiers.assignSkierToSubscription(id, link.subscriptionId());
        return ResponseEntity.noContent().build();
    }

    @PutMapping(PATH + "/{id}/pistes/{pisteId}")
    ResponseEntity<Void> assignToPiste(@PathVariable @Positive long id, @PathVariable @Positive long pisteId) {
        pistes.requireActive(pisteId);
        skiers.assignSkierToPiste(id, pisteId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping(PATH + "/{id}")
    ResponseEntity<Void> deleteById(@PathVariable @Positive long id) {
        skiers.removeSkier(id);
        return ResponseEntity.noContent().build();
    }

    @Hidden
    @GetMapping("/internal/v1/skiers/{id}/course-eligibility")
    SkierServicesImpl.Eligibility eligibility(@PathVariable @Positive long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate on) {
        return skiers.eligibility(id, on);
    }

    record SubscriptionLink(@NotNull @Positive Long subscriptionId) {}
}
