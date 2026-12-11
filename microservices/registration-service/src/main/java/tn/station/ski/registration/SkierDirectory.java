package tn.station.ski.registration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@FeignClient(name = "skier-service")
interface SkierDirectory {
    @GetMapping("/internal/v1/skiers/{id}/course-eligibility")
    Eligibility eligibility(@PathVariable("id") long id, @RequestParam("on") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate on);

    record Eligibility(boolean active, String ageGroup) {}
}
