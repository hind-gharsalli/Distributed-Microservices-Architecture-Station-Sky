package tn.station.ski.school;

import java.net.URI;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/instructors")
class InstructorRestController {
    private final InstructorServicesImpl instructors;

    InstructorRestController(InstructorServicesImpl instructors) {
        this.instructors = instructors;
    }

    @PostMapping
    ResponseEntity<InstructorResponse> addInstructor(@Valid @RequestBody InstructorDTO input) {
        var instructor = instructors.addInstructor(input);
        return ResponseEntity.created(URI.create("/api/v1/instructors/" + instructor.id())).body(instructor);
    }

    @GetMapping("/{id}")
    InstructorResponse getById(@PathVariable @Positive long id) {
        return instructors.retrieveInstructor(id);
    }

    @PutMapping("/{id}")
    InstructorResponse updateInstructor(@PathVariable @Positive long id, @Valid @RequestBody InstructorDTO input) {
        return instructors.updateInstructor(id, input);
    }

    @GetMapping
    PageResponse<InstructorResponse> getAllInstructors(@RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(instructors.retrieveAllInstructors(PageRequest.of(page, size, Sort.by("numInstructor"))));
    }
}
