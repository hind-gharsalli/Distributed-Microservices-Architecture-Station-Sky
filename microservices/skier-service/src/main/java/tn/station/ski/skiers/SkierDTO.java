package tn.station.ski.skiers;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

record SkierDTO(@NotBlank @Size(max = 120) String firstName,
                @NotBlank @Size(max = 120) String lastName,
                @NotNull @PastOrPresent LocalDate dateOfBirth,
                @Size(max = 120) String city,
                @Valid @NotNull SubscriptionDTO subscription,
                @Size(max = 0, message = "La création avec inscriptions relève de l’ancienne API") List<Object> registrations) {
}
