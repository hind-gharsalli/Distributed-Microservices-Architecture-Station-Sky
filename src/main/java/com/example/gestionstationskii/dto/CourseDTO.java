package com.example.gestionstationskii.dto;

import com.example.gestionstationskii.entities.Support;
import com.example.gestionstationskii.entities.TypeCourse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Données reçues par l'API pour créer ou modifier un cours. */
@Getter
@Setter
@NoArgsConstructor
public class CourseDTO {
    private Long numCourse;
    private int level;
    private TypeCourse typeCourse;
    private Support support;
    private Float price;
    private int timeSlot;
}
