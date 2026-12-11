package tn.station.ski.school;

import java.math.BigDecimal;

record CourseResponse(long id, int level, TypeCourse typeCourse, Support support, BigDecimal price,
                      int timeSlot, Long instructorId) {
    static CourseResponse from(Course course) {
        return new CourseResponse(course.numCourse, course.level, course.typeCourse, course.support, course.price,
                course.timeSlot, course.instructor == null ? null : course.instructor.numInstructor);
    }
}
