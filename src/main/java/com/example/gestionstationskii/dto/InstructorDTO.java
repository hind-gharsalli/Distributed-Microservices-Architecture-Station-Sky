package com.example.gestionstationskii.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.Set;

/** Données reçues par l'API pour créer ou modifier un moniteur. */
@Getter
@Setter
@NoArgsConstructor
public class InstructorDTO {
    private Long numInstructor;
    private String firstName;
    private String lastName;
    private LocalDate dateOfHire;
    private Set<CourseDTO> courses;
}
