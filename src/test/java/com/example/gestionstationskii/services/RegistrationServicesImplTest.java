package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.*;
import com.example.gestionstationskii.repositories.ICourseRepository;
import com.example.gestionstationskii.repositories.ISkierRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

// Tests d'intégration sans Mockito : vrai service + vrais repositories sur H2 en mémoire
@SpringBootTest
@Transactional
class RegistrationServicesImplTest {

    @Autowired
    private IRegistrationServices registrationServices;

    @Autowired
    private ISkierRepository skierRepository;

    @Autowired
    private ICourseRepository courseRepository;

    private Skier skier;
    private Course course;

    @BeforeEach
    void setUp() {
        skier = skierRepository.save(new Skier(null, "Sarra", "Ben Ali",
                LocalDate.of(2000, 5, 10), "Tunis", null, null, null));
        course = courseRepository.save(
                new Course(null, 1, TypeCourse.INDIVIDUAL, Support.SKI, 100f, 2, null));
    }

    @Test
    void addRegistrationAndAssignToSkier_linksSkier() {
        Registration saved = registrationServices.addRegistrationAndAssignToSkier(
                new Registration(null, 1, null, null), skier.getNumSkier());

        assertNotNull(saved.getNumRegistration());
        assertEquals(skier.getNumSkier(), saved.getSkier().getNumSkier());
    }

    @Test
    void assignRegistrationToCourse_linksCourse() {
        Registration registration = registrationServices.addRegistrationAndAssignToSkier(
                new Registration(null, 1, null, null), skier.getNumSkier());

        Registration updated = registrationServices.assignRegistrationToCourse(
                registration.getNumRegistration(), course.getNumCourse());

        assertEquals(registration.getNumRegistration(), updated.getNumRegistration());
        assertEquals(course.getNumCourse(), updated.getCourse().getNumCourse());
    }

    @Test
    void addRegistrationAndAssignToSkierAndCourse_individualCourse_saves() {
        Registration saved = registrationServices.addRegistrationAndAssignToSkierAndCourse(
                new Registration(null, 3, null, null), skier.getNumSkier(), course.getNumCourse());

        assertNotNull(saved);
        assertNotNull(saved.getNumRegistration());
        assertEquals(skier.getNumSkier(), saved.getSkier().getNumSkier());
        assertEquals(course.getNumCourse(), saved.getCourse().getNumCourse());
    }

    @Test
    void addRegistrationAndAssignToSkierAndCourse_duplicateSameWeek_returnsNull() {
        registrationServices.addRegistrationAndAssignToSkierAndCourse(
                new Registration(null, 3, null, null), skier.getNumSkier(), course.getNumCourse());

        Registration duplicate = registrationServices.addRegistrationAndAssignToSkierAndCourse(
                new Registration(null, 3, null, null), skier.getNumSkier(), course.getNumCourse());

        assertNull(duplicate);
    }
}
