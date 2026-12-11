package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Course;
import com.example.gestionstationskii.entities.Support;
import com.example.gestionstationskii.entities.TypeCourse;
import com.example.gestionstationskii.repositories.ICourseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Tests unitaires avec Mockito : le repository est simulé, aucune base de données
@ExtendWith(MockitoExtension.class)
class CourseServicesImplMockTest {

    @Mock
    private ICourseRepository courseRepository;

    @InjectMocks
    private CourseServicesImpl courseServices;

    private Course course;

    @BeforeEach
    void setUp() {
        course = new Course(1L, 2, TypeCourse.COLLECTIVE_ADULT, Support.SKI, 150f, 3, null);
    }

    @Test
    void retrieveAllCourses_returnsRepositoryContent() {
        when(courseRepository.findAll()).thenReturn(Collections.singletonList(course));

        List<Course> result = courseServices.retrieveAllCourses();

        assertEquals(1, result.size());
        assertEquals(TypeCourse.COLLECTIVE_ADULT, result.get(0).getTypeCourse());
        verify(courseRepository).findAll();
    }

    @Test
    void addCourse_savesAndReturnsCourse() {
        when(courseRepository.save(course)).thenReturn(course);

        Course saved = courseServices.addCourse(course);

        assertEquals(150f, saved.getPrice());
        verify(courseRepository).save(course);
    }

    @Test
    void updateCourse_savesModifiedCourse() {
        course.setPrice(200f);
        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> inv.getArgument(0));

        Course updated = courseServices.updateCourse(course);

        assertEquals(200f, updated.getPrice());
        verify(courseRepository).save(course);
    }

    @Test
    void retrieveCourse_returnsCourseWhenFound() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));

        Course found = courseServices.retrieveCourse(1L);

        assertNotNull(found);
        assertEquals(1L, found.getNumCourse());
        verify(courseRepository).findById(1L);
    }
}
