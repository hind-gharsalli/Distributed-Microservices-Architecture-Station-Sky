package tn.station.ski.school;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class CourseServicesImpl {
    private final ICourseRepository courses;
    private final IInstructorRepository instructors;

    CourseServicesImpl(ICourseRepository courses, IInstructorRepository instructors) {
        this.courses = courses;
        this.instructors = instructors;
    }

    @Transactional
    public CourseResponse addCourse(CourseDTO input) {
        return CourseResponse.from(courses.save(new Course(input)));
    }

    @Transactional(readOnly = true)
    public CourseResponse retrieveCourse(long id) {
        return CourseResponse.from(courses.findById(id).orElseThrow(this::courseNotFound));
    }

    @Transactional(readOnly = true)
    public Page<CourseResponse> retrieveAllCourses(Support support, TypeCourse type, Long instructorId, Pageable pageable) {
        Specification<Course> filter = Specification.unrestricted();
        if (support != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("support"), support));
        if (type != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("typeCourse"), type));
        if (instructorId != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("instructor").get("numInstructor"), instructorId));
        return courses.findAll(filter, pageable).map(CourseResponse::from);
    }

    @Transactional
    public CourseResponse updateCourse(long id, CourseDTO input) {
        var course = courses.lockById(id).orElseThrow(this::courseNotFound);
        course.update(input);
        return CourseResponse.from(course);
    }

    @Transactional
    public void assignInstructor(long courseId, long instructorId) {
        var instructor = instructors.findById(instructorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Moniteur introuvable"));
        var course = courses.lockById(courseId).orElseThrow(this::courseNotFound);
        course.instructor = instructor;
    }

    private ResponseStatusException courseNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Cours introuvable");
    }
}
