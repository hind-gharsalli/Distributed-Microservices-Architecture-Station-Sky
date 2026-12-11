package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Course;
import com.example.gestionstationskii.entities.Support;
import com.example.gestionstationskii.entities.TypeCourse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

// Tests d'intégration sans Mockito : vrai service + vrai repository sur H2 en mémoire
@SpringBootTest
@Transactional
class CourseServicesImplTest {

    @Autowired
    private ICourseServices courseServices;

    private Course newCourse(float price) {
        return new Course(null, 1, TypeCourse.INDIVIDUAL, Support.SNOWBOARD, price, 2, null);
    }

    @Test
    void addCourse_generatesId() {
        Course saved = courseServices.addCourse(newCourse(100f));

        assertNotNull(saved.getNumCourse());
    }

    @Test
    void retrieveCourse_returnsSavedCourse() {
        Course saved = courseServices.addCourse(newCourse(120f));

        Course found = courseServices.retrieveCourse(saved.getNumCourse());

        assertNotNull(found);
        assertEquals(Support.SNOWBOARD, found.getSupport());
        assertEquals(120f, found.getPrice());
    }

    @Test
    void updateCourse_persistsChanges() {
        Course saved = courseServices.addCourse(newCourse(100f));
        saved.setPrice(250f);
        saved.setLevel(3);

        courseServices.updateCourse(saved);
        Course found = courseServices.retrieveCourse(saved.getNumCourse());

        assertEquals(250f, found.getPrice());
        assertEquals(3, found.getLevel());
    }

    @Test
    void retrieveCourse_returnsNullForUnknownId() {
        assertNull(courseServices.retrieveCourse(-1L));
    }
}
