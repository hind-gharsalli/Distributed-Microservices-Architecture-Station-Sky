package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.*;
import com.example.gestionstationskii.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Tests unitaires avec Mockito : les repositories sont simulés, aucune base de données
@ExtendWith(MockitoExtension.class)
class SkierServicesImplMockTest {

    @Mock
    private ISkierRepository skierRepository;

    @Mock
    private IPisteRepository pisteRepository;

    @Mock
    private ICourseRepository courseRepository;

    @Mock
    private IRegistrationRepository registrationRepository;

    @Mock
    private ISubscriptionRepository subscriptionRepository;

    @InjectMocks
    private SkierServicesImpl skierServices;

    private Skier skier;

    @BeforeEach
    void setUp() {
        Subscription subscription = new Subscription(null, LocalDate.of(2026, 1, 15),
                null, 100f, TypeSubscription.MONTHLY);
        skier = new Skier(1L, "Sarra", "Ben Ali", LocalDate.of(2000, 5, 10),
                "Tunis", subscription, null, null);
    }

    @Test
    void retrieveAllSkiers_returnsRepositoryContent() {
        when(skierRepository.findAll()).thenReturn(Collections.singletonList(skier));

        List<Skier> result = skierServices.retrieveAllSkiers();

        assertEquals(1, result.size());
        assertSame(skier, result.get(0));
        verify(skierRepository).findAll();
    }

    @Test
    void addSkier_setsMonthlySubscriptionEndDate() {
        when(skierRepository.save(skier)).thenReturn(skier);

        Skier saved = skierServices.addSkier(skier);

        assertSame(skier, saved);
        assertEquals(LocalDate.of(2026, 2, 15), saved.getSubscription().getEndDate());
        verify(skierRepository).save(skier);
    }

    @Test
    void addSkier_setsSemestrielSubscriptionEndDate() {
        skier.getSubscription().setTypeSub(TypeSubscription.SEMESTRIEL);
        when(skierRepository.save(skier)).thenReturn(skier);

        Skier saved = skierServices.addSkier(skier);

        assertEquals(LocalDate.of(2026, 7, 15), saved.getSubscription().getEndDate());
        verify(skierRepository).save(skier);
    }

    @Test
    void addSkier_setsAnnualSubscriptionEndDate() {
        skier.getSubscription().setTypeSub(TypeSubscription.ANNUAL);
        when(skierRepository.save(skier)).thenReturn(skier);

        Skier saved = skierServices.addSkier(skier);

        assertEquals(LocalDate.of(2027, 1, 15), saved.getSubscription().getEndDate());
        verify(skierRepository).save(skier);
    }

    @Test
    void retrieveSkier_returnsSkierWhenFound() {
        when(skierRepository.findById(1L)).thenReturn(Optional.of(skier));

        Skier found = skierServices.retrieveSkier(1L);

        assertSame(skier, found);
        verify(skierRepository).findById(1L);
    }

    @Test
    void retrieveSkier_returnsNullWhenNotFound() {
        when(skierRepository.findById(99L)).thenReturn(Optional.empty());

        assertNull(skierServices.retrieveSkier(99L));
        verify(skierRepository).findById(99L);
    }

    @Test
    void removeSkier_callsDeleteById() {
        skierServices.removeSkier(1L);

        verify(skierRepository).deleteById(1L);
    }

    @Test
    void assignSkierToSubscription_savesNewSubscription() {
        Subscription subscription = new Subscription(2L, LocalDate.of(2026, 1, 15),
                LocalDate.of(2027, 1, 15), 1000f, TypeSubscription.ANNUAL);
        when(skierRepository.findById(1L)).thenReturn(Optional.of(skier));
        when(subscriptionRepository.findById(2L)).thenReturn(Optional.of(subscription));
        when(skierRepository.save(skier)).thenReturn(skier);

        Skier saved = skierServices.assignSkierToSubscription(1L, 2L);

        assertSame(subscription, saved.getSubscription());
        verify(skierRepository).findById(1L);
        verify(subscriptionRepository).findById(2L);
        verify(skierRepository).save(skier);
    }

    @Test
    void addSkierAndAssignToCourse_linksEveryRegistrationToSavedSkierAndCourse() {
        Course course = new Course(2L, 1, TypeCourse.INDIVIDUAL, Support.SKI, 100f, 2, null);
        Registration first = new Registration(null, 1, null, null);
        Registration second = new Registration(null, 2, null, null);
        Skier savedSkier = new Skier(3L, skier.getFirstName(), skier.getLastName(),
                skier.getDateOfBirth(), skier.getCity(), skier.getSubscription(), null,
                new HashSet<>(Arrays.asList(first, second)));
        when(skierRepository.save(skier)).thenReturn(savedSkier);
        when(courseRepository.getById(2L)).thenReturn(course);

        Skier saved = skierServices.addSkierAndAssignToCourse(skier, 2L);

        assertSame(savedSkier, saved);
        assertSame(savedSkier, first.getSkier());
        assertSame(savedSkier, second.getSkier());
        assertSame(course, first.getCourse());
        assertSame(course, second.getCourse());
        verify(skierRepository).save(skier);
        verify(courseRepository).getById(2L);
        verify(registrationRepository).save(first);
        verify(registrationRepository).save(second);
    }

    @Test
    void assignSkierToPiste_initializesMissingPisteSet() {
        Piste piste = new Piste(2L, "Piste Bleue", Color.BLUE, 1500, 25, null);
        when(skierRepository.findById(1L)).thenReturn(Optional.of(skier));
        when(pisteRepository.findById(2L)).thenReturn(Optional.of(piste));
        when(skierRepository.save(skier)).thenReturn(skier);

        Skier saved = skierServices.assignSkierToPiste(1L, 2L);

        assertEquals(1, saved.getPistes().size());
        assertTrue(saved.getPistes().contains(piste));
        verify(pisteRepository).findById(2L);
        verify(skierRepository).save(skier);
    }

    @Test
    void assignSkierToPiste_preservesExistingPistes() {
        Piste existing = new Piste(2L, "Piste Bleue", Color.BLUE, 1500, 25, null);
        Piste added = new Piste(3L, "Piste Rouge", Color.RED, 1200, 30, null);
        skier.setPistes(new HashSet<>(Collections.singletonList(existing)));
        when(skierRepository.findById(1L)).thenReturn(Optional.of(skier));
        when(pisteRepository.findById(3L)).thenReturn(Optional.of(added));
        when(skierRepository.save(skier)).thenReturn(skier);

        Skier saved = skierServices.assignSkierToPiste(1L, 3L);

        assertEquals(2, saved.getPistes().size());
        assertTrue(saved.getPistes().contains(existing));
        assertTrue(saved.getPistes().contains(added));
        verify(pisteRepository).findById(3L);
        verify(skierRepository).save(skier);
    }

    @Test
    void retrieveSkiersBySubscriptionType_returnsMatchingSkiers() {
        when(skierRepository.findBySubscription_TypeSub(TypeSubscription.MONTHLY))
                .thenReturn(Collections.singletonList(skier));

        List<Skier> result = skierServices.retrieveSkiersBySubscriptionType(TypeSubscription.MONTHLY);

        assertEquals(1, result.size());
        assertSame(skier, result.get(0));
        verify(skierRepository).findBySubscription_TypeSub(TypeSubscription.MONTHLY);
    }
}
