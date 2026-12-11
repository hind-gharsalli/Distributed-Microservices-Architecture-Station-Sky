package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Subscription;
import com.example.gestionstationskii.entities.TypeSubscription;
import com.example.gestionstationskii.repositories.ISubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import javax.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@Import(SubscriptionServicesImpl.class)
class SubscriptionServicesImplTest {

    @Autowired
    private SubscriptionServicesImpl subscriptionServices;

    @Autowired
    private ISubscriptionRepository subscriptionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void addSubscription_persistsAnnualSubscriptionWithEndDate() {
        // Arrange
        Subscription subscription = new Subscription(null, LocalDate.of(2026, 1, 15),
                null, 1000f, TypeSubscription.ANNUAL);

        // Act
        Subscription saved = subscriptionServices.addSubscription(subscription);
        entityManager.flush();
        entityManager.clear();

        // Assert
        assertNotNull(saved.getNumSub());
        Subscription found = subscriptionRepository.findById(saved.getNumSub()).orElseThrow(AssertionError::new);
        assertEquals(LocalDate.of(2027, 1, 15), found.getEndDate());
        assertEquals(TypeSubscription.ANNUAL, found.getTypeSub());
    }

    @Test
    void updateSubscription_persistsNewPrice() {
        // Arrange
        Subscription saved = subscriptionRepository.save(new Subscription(null,
                LocalDate.of(2026, 1, 15), LocalDate.of(2026, 2, 15), 100f, TypeSubscription.MONTHLY));
        entityManager.flush();
        entityManager.clear();
        saved.setPrice(150f);

        // Act
        subscriptionServices.updateSubscription(saved);
        entityManager.flush();
        entityManager.clear();

        // Assert
        Subscription found = subscriptionRepository.findById(saved.getNumSub()).orElseThrow(AssertionError::new);
        assertEquals(Float.valueOf(150f), found.getPrice());
    }

    @Test
    void retrieveSubscriptionById_returnsPersistedFields() {
        // Arrange
        Subscription saved = subscriptionRepository.save(new Subscription(null,
                LocalDate.of(2026, 3, 10), LocalDate.of(2026, 9, 10), 500f, TypeSubscription.SEMESTRIEL));
        entityManager.flush();
        entityManager.clear();

        // Act
        Subscription found = subscriptionServices.retrieveSubscriptionById(saved.getNumSub());

        // Assert
        assertNotNull(found);
        assertEquals(saved.getNumSub(), found.getNumSub());
        assertEquals(LocalDate.of(2026, 3, 10), found.getStartDate());
        assertEquals(LocalDate.of(2026, 9, 10), found.getEndDate());
        assertEquals(Float.valueOf(500f), found.getPrice());
        assertEquals(TypeSubscription.SEMESTRIEL, found.getTypeSub());
    }

    @Test
    void retrieveSubscriptionsByDates_returnsOnlySubscriptionsInsideInterval() {
        // Arrange
        Subscription first = subscriptionRepository.save(new Subscription(null,
                LocalDate.of(2026, 2, 10), LocalDate.of(2026, 3, 10), 100f, TypeSubscription.MONTHLY));
        Subscription second = subscriptionRepository.save(new Subscription(null,
                LocalDate.of(2026, 2, 20), LocalDate.of(2026, 3, 20), 100f, TypeSubscription.MONTHLY));
        Subscription outside = subscriptionRepository.save(new Subscription(null,
                LocalDate.of(2026, 3, 10), LocalDate.of(2026, 4, 10), 100f, TypeSubscription.MONTHLY));
        entityManager.flush();
        entityManager.clear();

        // Act
        List<Subscription> found = subscriptionServices.retrieveSubscriptionsByDates(
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28));

        // Assert
        List<Long> ids = found.stream().map(Subscription::getNumSub).collect(Collectors.toList());
        assertEquals(2, ids.size());
        assertTrue(ids.contains(first.getNumSub()));
        assertTrue(ids.contains(second.getNumSub()));
        assertFalse(ids.contains(outside.getNumSub()));
    }
}
