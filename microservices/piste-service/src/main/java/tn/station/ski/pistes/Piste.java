package tn.station.ski.pistes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
class Piste {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long numPiste;
    @Column(nullable = false, length = 120)
    private String namePiste;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Color color;
    private int length;
    private int slope;
    private boolean archived;

    protected Piste() {}

    Piste(String namePiste, Color color, int length, int slope) {
        this.namePiste = namePiste;
        this.color = color;
        this.length = length;
        this.slope = slope;
    }

    void archive() {
        archived = true;
    }

    PisteResponse toResponse() {
        return new PisteResponse(numPiste, namePiste, color, length, slope, archived);
    }
}
