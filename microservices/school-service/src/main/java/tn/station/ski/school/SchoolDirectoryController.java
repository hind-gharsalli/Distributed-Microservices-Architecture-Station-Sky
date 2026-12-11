package tn.station.ski.school;

import java.util.List;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Hidden
@RestController
@RequestMapping("/internal/v1")
class SchoolDirectoryController {
    private final ICourseRepository courses;
    private final IInstructorRepository instructors;

    SchoolDirectoryController(ICourseRepository courses, IInstructorRepository instructors) {
        this.courses = courses;
        this.instructors = instructors;
    }

    @GetMapping("/courses/{id}/registration-policy")
    Policy policy(@PathVariable long id) {
        var course = courses.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new Policy(true, course.typeCourse, course.support);
    }

    @GetMapping("/instructors/{id}/courses")
    List<Long> courses(@PathVariable long id, @RequestParam Support support) {
        if (!instructors.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return courses.findIdsByInstructorAndSupport(id, support);
    }

    record Policy(boolean active, TypeCourse typeCourse, Support support) {}
}
