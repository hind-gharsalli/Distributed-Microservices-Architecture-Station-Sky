package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Course;
import com.example.gestionstationskii.entities.Instructor;
import com.example.gestionstationskii.entities.Support;
import com.example.gestionstationskii.entities.TypeCourse;
import com.example.gestionstationskii.repositories.ICourseRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

// Tests d'intégration sans Mockito : vrai service + vrais repositories sur H2 en mémoire
@SpringBootTest
@Transactional
class InstructorServicesImplTest {

    @Autowired
    private IInstructorServices instructorServices;

    @Autowired
    private ICourseRepository courseRepository;

    @Autowired
    private EntityManager entityManager;

    private Instructor newInstructor(String firstName) {
        return new Instructor(null, firstName, "Ben Ali", LocalDate.of(2020, 1, 15), null);
    }

    @Test
    void addInstructor_generatesId() {
        Instructor saved = instructorServices.addInstructor(newInstructor("Amine"));

        assertNotNull(saved.getNumInstructor());
    }

    @Test
    void retrieveInstructor_returnsSavedInstructor() {
        Instructor saved = instructorServices.addInstructor(newInstructor("Amine"));
        entityManager.flush();
        entityManager.clear();

        Instructor found = instructorServices.retrieveInstructor(saved.getNumInstructor());

        assertNotNull(found);
        assertEquals("Amine", found.getFirstName());
        assertEquals(LocalDate.of(2020, 1, 15), found.getDateOfHire());
    }

    @Test
    void retrieveAllInstructors_containsAddedInstructors() {
        int before = instructorServices.retrieveAllInstructors().size();
        instructorServices.addInstructor(newInstructor("Amine"));
        instructorServices.addInstructor(newInstructor("Sarra"));

        assertEquals(before + 2, instructorServices.retrieveAllInstructors().size());
    }

    @Test
    void updateInstructor_persistsChanges() {
        Instructor saved = instructorServices.addInstructor(newInstructor("Amine"));
        entityManager.flush();
        entityManager.clear();
        saved.setLastName("Trabelsi");
        saved.setDateOfHire(LocalDate.of(2021, 3, 10));

        instructorServices.updateInstructor(saved);
        entityManager.flush();
        entityManager.clear();
        Instructor found = instructorServices.retrieveInstructor(saved.getNumInstructor());

        assertNotNull(found);
        assertEquals("Trabelsi", found.getLastName());
        assertEquals(LocalDate.of(2021, 3, 10), found.getDateOfHire());
    }

    @Test
    void retrieveInstructor_returnsNullForUnknownId() {
        assertNull(instructorServices.retrieveInstructor(-1L));
    }

    @Test
    void addInstructorAndAssignToCourse_persistsCourseAssociation() {
        Course course = courseRepository.save(
                new Course(null, 1, TypeCourse.INDIVIDUAL, Support.SKI, 100f, 2, null));

        Instructor saved = instructorServices.addInstructorAndAssignToCourse(
                newInstructor("Amine"), course.getNumCourse());
        entityManager.flush();
        entityManager.clear();
        Instructor found = instructorServices.retrieveInstructor(saved.getNumInstructor());

        assertNotNull(found);
        assertEquals(1, found.getCourses().size());
        assertEquals(course.getNumCourse(), found.getCourses().iterator().next().getNumCourse());
    }
}
