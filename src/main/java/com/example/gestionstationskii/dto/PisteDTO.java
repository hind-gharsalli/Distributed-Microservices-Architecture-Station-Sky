package com.example.gestionstationskii.dto;

import com.example.gestionstationskii.entities.Color;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Données reçues par l'API pour créer une piste (l'entité JPA n'est pas exposée en entrée). */
@Getter
@Setter
@NoArgsConstructor
public class PisteDTO {
    private Long numPiste;
    private String namePiste;
    private Color color;
    private int length;
    private int slope;
}
