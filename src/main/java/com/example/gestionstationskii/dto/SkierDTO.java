package com.example.gestionstationskii.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.Set;

/** Données reçues par l'API pour créer un skieur (avec son abonnement et ses inscriptions éventuelles). */
@Getter
@Setter
@NoArgsConstructor
public class SkierDTO {
    private Long numSkier;
    private String firstName;
    private String lastName;
    private LocalDate dateOfBirth;
    private String city;
    private SubscriptionDTO subscription;
    private Set<RegistrationDTO> registrations;
}
