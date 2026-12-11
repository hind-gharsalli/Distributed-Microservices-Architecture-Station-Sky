package tn.station.ski.registration;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "school-service")
interface SchoolDirectory {
    @GetMapping("/internal/v1/courses/{id}/registration-policy")
    Policy policy(@PathVariable("id") long id);

    @GetMapping("/internal/v1/instructors/{id}/courses")
    List<Long> courses(@PathVariable("id") long id, @RequestParam("support") String support);

    record Policy(boolean active, String typeCourse, String support) {}
}
