package tn.station.ski.school;

import java.time.LocalDate;
import java.util.List;

record InstructorResponse(long id, String firstName, String lastName, LocalDate dateOfHire, List<Long> courseIds) {
    static InstructorResponse from(Instructor instructor, List<Long> courseIds) {
        return new InstructorResponse(instructor.numInstructor, instructor.firstName, instructor.lastName,
                instructor.dateOfHire, courseIds);
    }
}
