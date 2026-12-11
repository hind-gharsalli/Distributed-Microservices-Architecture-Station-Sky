package com.example.gestionstationskii.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Données reçues par l'API pour créer une inscription (skieur et cours sont fournis dans l'URL). */
@Getter
@Setter
@NoArgsConstructor
public class RegistrationDTO {
    private Long numRegistration;
    private int numWeek;
}
