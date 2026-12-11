package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.*;
import com.example.gestionstationskii.repositories.ICourseRepository;
import com.example.gestionstationskii.repositories.IRegistrationRepository;
import com.example.gestionstationskii.repositories.ISkierRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Tests unitaires avec Mockito : les repositories sont simulés, aucune base de données
@ExtendWith(MockitoExtension.class)
class RegistrationServicesImplMockTest {

    @Mock
    private IRegistrationRepository registrationRepository;

    @Mock
    private ISkierRepository skierRepository;

    @Mock
    private ICourseRepository courseRepository;

    @InjectMocks
    private RegistrationServicesImpl registrationServices;

    private Skier adult;
    private Course collectiveChildren;
    private Course collectiveAdult;

    @BeforeEach
    void setUp() {
        adult = new Skier(1L, "Sarra", "Ben Ali", LocalDate.of(2000, 5, 10), "Tunis", null, null, null);
        collectiveChildren = new Course(10L, 1, TypeCourse.COLLECTIVE_CHILDREN, Support.SKI, 100f, 2, null);
        collectiveAdult = new Course(20L, 1, TypeCourse.COLLECTIVE_ADULT, Support.SKI, 100f, 2, null);
    }

    @Test
    void addRegistrationAndAssignToSkier_savesWithSkier() {
        Registration registration = new Registration(null, 1, null, null);
        when(skierRepository.findById(1L)).thenReturn(Optional.of(adult));
        when(registrationRepository.save(registration)).thenReturn(registration);

        Registration saved = registrationServices.addRegistrationAndAssignToSkier(registration, 1L);

        assertSame(adult, saved.getSkier());
        verify(registrationRepository).save(registration);
    }

    @Test
    void addRegistrationAndAssignToSkierAndCourse_unknownSkierOrCourse_returnsNull() {
        when(skierRepository.findById(99L)).thenReturn(Optional.empty());
        when(courseRepository.findById(10L)).thenReturn(Optional.of(collectiveChildren));

        Registration result = registrationServices.addRegistrationAndAssignToSkierAndCourse(
                new Registration(null, 1, null, null), 99L, 10L);

        assertNull(result);
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void addRegistrationAndAssignToSkierAndCourse_collectiveChildren_adultSkier_notSaved() {
        Registration registration = new Registration(null, 1, null, null);
        when(skierRepository.findById(1L)).thenReturn(Optional.of(adult));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(collectiveChildren));
        when(registrationRepository.countDistinctByNumWeekAndSkier_NumSkierAndCourse_NumCourse(1, 1L, 10L))
                .thenReturn(0L);

        Registration result = registrationServices.addRegistrationAndAssignToSkierAndCourse(registration, 1L, 10L);

        assertSame(registration, result);
        assertNull(result.getSkier());
        assertNull(result.getCourse());
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void addRegistrationAndAssignToSkierAndCourse_fullCourse_returnsNull() {
        Registration registration = new Registration(null, 1, null, null);
        when(skierRepository.findById(1L)).thenReturn(Optional.of(adult));
        when(courseRepository.findById(20L)).thenReturn(Optional.of(collectiveAdult));
        when(registrationRepository.countDistinctByNumWeekAndSkier_NumSkierAndCourse_NumCourse(1, 1L, 20L))
                .thenReturn(0L);
        when(registrationRepository.countByCourseAndNumWeek(collectiveAdult, 1)).thenReturn(6L);

        Registration result = registrationServices.addRegistrationAndAssignToSkierAndCourse(registration, 1L, 20L);

        assertNull(result);
        verify(registrationRepository, never()).save(any());
    }
}
