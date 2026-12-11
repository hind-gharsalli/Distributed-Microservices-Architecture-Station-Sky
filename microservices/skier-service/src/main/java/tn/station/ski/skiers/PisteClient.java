package tn.station.ski.skiers;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "piste-service")
interface PisteClient {
    @GetMapping("/api/v1/pistes/{id}")
    PisteState findById(@PathVariable("id") long id);

    record PisteState(Long id, Boolean archived) {}
}
