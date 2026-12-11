package tn.station.ski.pistes;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record PisteRequest(
        @NotBlank @Size(max = 120) String namePiste,
        @NotNull Color color,
        @NotNull @Positive Integer length,
        @NotNull @PositiveOrZero Integer slope) {

    Piste toEntity() {
        return new Piste(namePiste, color, length, slope);
    }
}
