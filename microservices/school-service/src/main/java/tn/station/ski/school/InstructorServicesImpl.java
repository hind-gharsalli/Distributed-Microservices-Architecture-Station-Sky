package tn.station.ski.school;

import java.util.List;
import java.util.TreeSet;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class InstructorServicesImpl {
    private final IInstructorRepository instructors;
    private final ICourseRepository courses;

    InstructorServicesImpl(IInstructorRepository instructors, ICourseRepository courses) {
        this.instructors = instructors;
        this.courses = courses;
    }

    @Transactional
    public InstructorResponse addInstructor(InstructorDTO input) {
        var instructor = instructors.save(new Instructor(input));
        replaceCourses(instructor, input.courseIds());
        return describe(instructor);
    }

    @Transactional
    public InstructorResponse updateInstructor(long id, InstructorDTO input) {
        var instructor = findInstructor(id);
        instructor.update(input);
        replaceCourses(instructor, input.courseIds());
        return describe(instructor);
    }

    @Transactional(readOnly = true)
    public InstructorResponse retrieveInstructor(long id) {
        return describe(findInstructor(id));
    }

    @Transactional(readOnly = true)
    public Page<InstructorResponse> retrieveAllInstructors(Pageable pageable) {
        return instructors.findAll(pageable).map(this::describe);
    }

    private void replaceCourses(Instructor instructor, List<Long> requested) {
        if (requested == null) return;
        var requestedIds = new TreeSet<>(requested);
        var changedIds = new TreeSet<>(courses.findIdsByInstructor(instructor.numInstructor));
        changedIds.addAll(requestedIds);
        for (long id : changedIds) {
            var course = courses.lockById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cours introuvable"));
            if (requestedIds.contains(id)) {
                course.instructor = instructor;
            } else if (course.instructor != null && instructor.numInstructor.equals(course.instructor.numInstructor)) {
                course.instructor = null;
            }
        }
    }

    private Instructor findInstructor(long id) {
        return instructors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Moniteur introuvable"));
    }

    private InstructorResponse describe(Instructor instructor) {
        return InstructorResponse.from(instructor, courses.findIdsByInstructor(instructor.numInstructor));
    }
}
