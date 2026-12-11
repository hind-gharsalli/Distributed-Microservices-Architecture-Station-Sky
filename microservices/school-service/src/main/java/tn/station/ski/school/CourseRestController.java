package tn.station.ski.school;

import java.net.URI;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@OpenAPIDefinition(info = @Info(title = "Station Ski — École", version = "v1"), servers = @Server(url = "/"))
@RestController
@RequestMapping("/api/v1/courses")
class CourseRestController {
    private final CourseServicesImpl courses;

    CourseRestController(CourseServicesImpl courses) {
        this.courses = courses;
    }

    @PostMapping
    ResponseEntity<CourseResponse> addCourse(@Valid @RequestBody CourseDTO input) {
        var course = courses.addCourse(input);
        return ResponseEntity.created(URI.create("/api/v1/courses/" + course.id())).body(course);
    }

    @GetMapping("/{id}")
    CourseResponse getById(@PathVariable @Positive long id) {
        return courses.retrieveCourse(id);
    }

    @PutMapping("/{id}")
    CourseResponse updateCourse(@PathVariable @Positive long id, @Valid @RequestBody CourseDTO input) {
        return courses.updateCourse(id, input);
    }

    @GetMapping
    PageResponse<CourseResponse> getAllCourses(@RequestParam(required = false) Support support,
            @RequestParam(required = false) TypeCourse type, @RequestParam(required = false) @Positive Long instructorId,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(courses.retrieveAllCourses(support, type, instructorId, PageRequest.of(page, size, Sort.by("numCourse"))));
    }

    @PutMapping("/{id}/instructor")
    ResponseEntity<Void> assignInstructor(@PathVariable @Positive long id, @Valid @RequestBody InstructorLink link) {
        courses.assignInstructor(id, link.instructorId());
        return ResponseEntity.noContent().build();
    }

    record InstructorLink(@NotNull @Positive Long instructorId) {}
}
