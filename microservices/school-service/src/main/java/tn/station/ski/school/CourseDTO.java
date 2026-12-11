package tn.station.ski.school;

import java.math.BigDecimal;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

record CourseDTO(int level, @NotNull TypeCourse typeCourse, @NotNull Support support,
                 @Digits(integer = 10, fraction = 2) BigDecimal price, int timeSlot) {
}
