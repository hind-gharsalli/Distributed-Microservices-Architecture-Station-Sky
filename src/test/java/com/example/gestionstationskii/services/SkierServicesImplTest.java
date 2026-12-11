package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.*;
import com.example.gestionstationskii.repositories.ICourseRepository;
import com.example.gestionstationskii.repositories.IPisteRepository;
import com.example.gestionstationskii.repositories.IRegistrationRepository;
import com.example.gestionstationskii.repositories.ISubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Tests d'intégration sans Mockito : vrai service + vrais repositories sur H2 en mémoire
@SpringBootTest
@Transactional
class SkierServicesImplTest {

    @Autowired
    private ISkierServices skierServices;

    @Autowired
    private ISubscriptionRepository subscriptionRepository;

    @Autowired
    private IPisteRepository pisteRepository;

    @Autowired
    private ICourseRepository courseRepository;

    @Autowired
    private IRegistrationRepository registrationRepository;

    @Autowired
    private EntityManager entityManager;

    private Skier newSkier(String firstName, TypeSubscription type) {
        Subscription subscription = new Subscription(null, LocalDate.of(2026, 1, 15),
                null, 100f, type);
        return new Skier(null, firstName, "Ben Ali", LocalDate.of(2000, 5, 10),
                "Tunis", subscription, null, null);
    }

    @Test
    void addSkier_generatesIdsAndPersistsSubscriptionEndDate() {
        Skier saved = skierServices.addSkier(newSkier("Sarra", TypeSubscription.MONTHLY));
        entityManager.flush();
        entityManager.clear();

        assertNotNull(saved.getNumSkier());
        Subscription subscription = subscriptionRepository.findById(saved.getSubscription().getNumSub())
                .orElse(null);
        assertNotNull(subscription);
        assertEquals(LocalDate.of(2026, 2, 15), subscription.getEndDate());
    }

    @Test
    void retrieveSkier_returnsSavedSkier() {
        Skier saved = skierServices.addSkier(newSkier("Sarra", TypeSubscription.ANNUAL));
        entityManager.flush();
        entityManager.clear();

        Skier found = skierServices.retrieveSkier(saved.getNumSkier());

        assertNotNull(found);
        assertEquals("Sarra", found.getFirstName());
        assertEquals("Tunis", found.getCity());
        assertEquals(LocalDate.of(2027, 1, 15), found.getSubscription().getEndDate());
    }

    @Test
    void retrieveSkier_returnsNullForUnknownId() {
        assertNull(skierServices.retrieveSkier(-1L));
    }

    @Test
    void retrieveAllSkiers_containsAddedSkiers() {
        int before = skierServices.retrieveAllSkiers().size();
        skierServices.addSkier(newSkier("Sarra", TypeSubscription.MONTHLY));
        skierServices.addSkier(newSkier("Amine", TypeSubscription.ANNUAL));

        assertEquals(before + 2, skierServices.retrieveAllSkiers().size());
    }

    @Test
    void removeSkier_deletesSkierAndSubscription() {
        Skier saved = skierServices.addSkier(newSkier("Sarra", TypeSubscription.MONTHLY));
        Long subscriptionId = saved.getSubscription().getNumSub();

        skierServices.removeSkier(saved.getNumSkier());
        entityManager.flush();
        entityManager.clear();

        assertNull(skierServices.retrieveSkier(saved.getNumSkier()));
        assertFalse(subscriptionRepository.existsById(subscriptionId));
    }

    @Test
    void assignSkierToSubscription_persistsNewSubscriptionAssociation() {
        Skier saved = skierServices.addSkier(newSkier("Sarra", TypeSubscription.MONTHLY));
        Subscription subscription = subscriptionRepository.save(new Subscription(null,
                LocalDate.of(2026, 1, 15), LocalDate.of(2027, 1, 15), 1000f, TypeSubscription.ANNUAL));

        skierServices.assignSkierToSubscription(saved.getNumSkier(), subscription.getNumSub());
        entityManager.flush();
        entityManager.clear();
        Skier found = skierServices.retrieveSkier(saved.getNumSkier());

        assertNotNull(found);
        assertEquals(subscription.getNumSub(), found.getSubscription().getNumSub());
        assertEquals(TypeSubscription.ANNUAL, found.getSubscription().getTypeSub());
    }

    @Test
    void addSkierAndAssignToCourse_persistsEveryRegistrationWithSkierAndCourse() {
        Course course = courseRepository.save(
                new Course(null, 1, TypeCourse.INDIVIDUAL, Support.SKI, 100f, 2, null));
        Skier skier = newSkier("Sarra", TypeSubscription.MONTHLY);
        Registration first = new Registration(null, 1, null, null);
        Registration second = new Registration(null, 2, null, null);
        skier.setRegistrations(new HashSet<>(Arrays.asList(first, second)));

        Skier saved = skierServices.addSkierAndAssignToCourse(skier, course.getNumCourse());
        entityManager.flush();
        entityManager.clear();

        assertNotNull(saved.getNumSkier());
        Skier found = skierServices.retrieveSkier(saved.getNumSkier());
        assertNotNull(found);
        assertEquals(2, found.getRegistrations().size());
        for (Registration registration : Arrays.asList(first, second)) {
            Registration persisted = registrationRepository.findById(registration.getNumRegistration())
                    .orElse(null);
            assertNotNull(persisted);
            assertEquals(registration.getNumWeek(), persisted.getNumWeek());
            assertEquals(saved.getNumSkier(), persisted.getSkier().getNumSkier());
            assertEquals(course.getNumCourse(), persisted.getCourse().getNumCourse());
        }
    }

    @Test
    void assignSkierToPiste_persistsAssociationsAndPreservesExistingPistes() {
        Skier saved = skierServices.addSkier(newSkier("Sarra", TypeSubscription.MONTHLY));
        Piste first = pisteRepository.save(new Piste(null, "Piste Bleue", Color.BLUE, 1500, 25, null));
        Piste second = pisteRepository.save(new Piste(null, "Piste Rouge", Color.RED, 1200, 30, null));

        skierServices.assignSkierToPiste(saved.getNumSkier(), first.getNumPiste());
        skierServices.assignSkierToPiste(saved.getNumSkier(), second.getNumPiste());
        entityManager.flush();
        entityManager.clear();
        Skier found = skierServices.retrieveSkier(saved.getNumSkier());

        assertNotNull(found);
        assertEquals(2, found.getPistes().size());
        assertTrue(found.getPistes().stream().anyMatch(piste -> piste.getNumPiste().equals(first.getNumPiste())));
        assertTrue(found.getPistes().stream().anyMatch(piste -> piste.getNumPiste().equals(second.getNumPiste())));
    }

    @Test
    void retrieveSkiersBySubscriptionType_returnsOnlyMatchingSkiers() {
        Skier monthly = skierServices.addSkier(newSkier("Sarra", TypeSubscription.MONTHLY));
        Skier annual = skierServices.addSkier(newSkier("Amine", TypeSubscription.ANNUAL));
        entityManager.flush();
        entityManager.clear();

        List<Skier> result = skierServices.retrieveSkiersBySubscriptionType(TypeSubscription.MONTHLY);

        assertTrue(result.stream().anyMatch(skier -> skier.getNumSkier().equals(monthly.getNumSkier())));
        assertFalse(result.stream().anyMatch(skier -> skier.getNumSkier().equals(annual.getNumSkier())));
        assertTrue(result.stream().allMatch(skier -> skier.getSubscription().getTypeSub() == TypeSubscription.MONTHLY));
    }
}
