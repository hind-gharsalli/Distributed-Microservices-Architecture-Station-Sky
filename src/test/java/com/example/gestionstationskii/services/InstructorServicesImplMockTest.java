package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Course;
import com.example.gestionstationskii.entities.Instructor;
import com.example.gestionstationskii.entities.Support;
import com.example.gestionstationskii.entities.TypeCourse;
import com.example.gestionstationskii.repositories.ICourseRepository;
import com.example.gestionstationskii.repositories.IInstructorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Tests unitaires avec Mockito : les repositories sont simulés, aucune base de données
@ExtendWith(MockitoExtension.class)
class InstructorServicesImplMockTest {

    @Mock
    private IInstructorRepository instructorRepository;

    @Mock
    private ICourseRepository courseRepository;

    @InjectMocks
    private InstructorServicesImpl instructorServices;

    private Instructor instructor;

    @BeforeEach
    void setUp() {
        instructor = new Instructor(1L, "Amine", "Ben Ali", LocalDate.of(2020, 1, 15), null);
    }

    @Test
    void retrieveAllInstructors_returnsRepositoryContent() {
        when(instructorRepository.findAll()).thenReturn(Collections.singletonList(instructor));

        List<Instructor> result = instructorServices.retrieveAllInstructors();

        assertEquals(1, result.size());
        assertSame(instructor, result.get(0));
        verify(instructorRepository).findAll();
    }

    @Test
    void addInstructor_savesAndReturnsInstructor() {
        when(instructorRepository.save(instructor)).thenReturn(instructor);

        Instructor saved = instructorServices.addInstructor(instructor);

        assertSame(instructor, saved);
        verify(instructorRepository).save(instructor);
    }

    @Test
    void updateInstructor_savesModifiedInstructor() {
        instructor.setLastName("Trabelsi");
        when(instructorRepository.save(instructor)).thenReturn(instructor);

        Instructor updated = instructorServices.updateInstructor(instructor);

        assertEquals("Trabelsi", updated.getLastName());
        verify(instructorRepository).save(instructor);
    }

    @Test
    void retrieveInstructor_returnsInstructorWhenFound() {
        when(instructorRepository.findById(1L)).thenReturn(Optional.of(instructor));

        Instructor found = instructorServices.retrieveInstructor(1L);

        assertSame(instructor, found);
        verify(instructorRepository).findById(1L);
    }

    @Test
    void retrieveInstructor_returnsNullWhenNotFound() {
        when(instructorRepository.findById(99L)).thenReturn(Optional.empty());

        assertNull(instructorServices.retrieveInstructor(99L));
        verify(instructorRepository).findById(99L);
    }

    @Test
    void addInstructorAndAssignToCourse_savesInstructorWithCourse() {
        Course course = new Course(2L, 1, TypeCourse.INDIVIDUAL, Support.SKI, 100f, 2, null);
        when(courseRepository.findById(2L)).thenReturn(Optional.of(course));
        when(instructorRepository.save(instructor)).thenReturn(instructor);

        Instructor saved = instructorServices.addInstructorAndAssignToCourse(instructor, 2L);

        assertSame(instructor, saved);
        assertEquals(1, saved.getCourses().size());
        assertTrue(saved.getCourses().contains(course));
        verify(courseRepository).findById(2L);
        verify(instructorRepository).save(instructor);
    }
}
