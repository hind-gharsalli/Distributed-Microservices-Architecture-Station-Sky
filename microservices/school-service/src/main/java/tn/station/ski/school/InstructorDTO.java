package tn.station.ski.school;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.constraints.*;

record InstructorDTO(@NotBlank @Size(max = 120) String firstName, @NotBlank @Size(max = 120) String lastName,
                     LocalDate dateOfHire, List<@NotNull @Positive Long> courseIds) {
}
