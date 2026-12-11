package tn.station.ski.pistes;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@OpenAPIDefinition(info = @Info(title = "Station Ski — Pistes", version = "v1"), servers = @Server(url = "/"))
@RestController
@RequestMapping("/api/v1/pistes")
class PisteRestController {
    private final PisteServicesImpl pisteService;

    PisteRestController(PisteServicesImpl pisteService) {
        this.pisteService = pisteService;
    }

    @GetMapping
    PistePage getAllPistes(@RequestParam(defaultValue = "0") @Min(0) int page,
                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var pistes = pisteService.retrieveAllPistes(PageRequest.of(page, size, Sort.by("numPiste")));
        return new PistePage(pistes.getContent(), page, size, pistes.getTotalElements());
    }

    @PostMapping
    ResponseEntity<PisteResponse> addPiste(@Valid @RequestBody PisteRequest request) {
        var piste = pisteService.addPiste(request);
        return ResponseEntity.created(URI.create("/api/v1/pistes/" + piste.id())).body(piste);
    }

    @GetMapping("/{id}")
    PisteResponse getById(@PathVariable @Min(1) long id) {
        return pisteService.retrievePiste(id);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> deleteById(@PathVariable @Min(1) long id) {
        pisteService.removePiste(id);
        return ResponseEntity.noContent().build();
    }

    record PistePage(List<PisteResponse> items, int page, int size, long total) {}
}
