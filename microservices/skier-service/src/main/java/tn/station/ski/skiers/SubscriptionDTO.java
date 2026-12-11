package tn.station.ski.skiers;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.*;

record SubscriptionDTO(@NotNull LocalDate startDate, LocalDate endDate,
                       @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal price,
                       @NotNull TypeSubscription typeSub) {
}
