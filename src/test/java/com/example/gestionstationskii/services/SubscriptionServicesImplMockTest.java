package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Skier;
import com.example.gestionstationskii.entities.Subscription;
import com.example.gestionstationskii.entities.TypeSubscription;
import com.example.gestionstationskii.repositories.ISkierRepository;
import com.example.gestionstationskii.repositories.ISubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionServicesImplMockTest {

    @Mock
    private ISubscriptionRepository subscriptionRepository;

    @Mock
    private ISkierRepository skierRepository;

    @InjectMocks
    private SubscriptionServicesImpl subscriptionServices;

    @Test
    void addSubscription_setsMonthlyEndDateAndSaves() {
        // Arrange
        Subscription subscription = new Subscription(null, LocalDate.of(2026, 1, 15),
                null, 100f, TypeSubscription.MONTHLY);
        when(subscriptionRepository.save(subscription)).thenReturn(subscription);

        // Act
        Subscription saved = subscriptionServices.addSubscription(subscription);

        // Assert
        assertSame(subscription, saved);
        assertEquals(LocalDate.of(2026, 2, 15), saved.getEndDate());
        verify(subscriptionRepository).save(subscription);
    }

    @Test
    void updateSubscription_savesAndReturnsSubscription() {
        // Arrange
        Subscription subscription = new Subscription(1L, LocalDate.of(2026, 1, 15),
                LocalDate.of(2026, 2, 15), 150f, TypeSubscription.MONTHLY);
        when(subscriptionRepository.save(subscription)).thenReturn(subscription);

        // Act
        Subscription updated = subscriptionServices.updateSubscription(subscription);

        // Assert
        assertSame(subscription, updated);
        verify(subscriptionRepository, times(1)).save(subscription);
    }

    @Test
    void retrieveSubscriptionById_returnsExistingSubscription() {
        // Arrange
        Subscription subscription = new Subscription(1L, LocalDate.of(2026, 1, 15),
                LocalDate.of(2026, 2, 15), 100f, TypeSubscription.MONTHLY);
        when(subscriptionRepository.findById(1L)).thenReturn(Optional.of(subscription));

        // Act
        Subscription found = subscriptionServices.retrieveSubscriptionById(1L);

        // Assert
        assertSame(subscription, found);
        verify(subscriptionRepository).findById(1L);
    }

    @Test
    void getSubscriptionByType_returnsRepositorySet() {
        // Arrange
        Subscription subscription = new Subscription(1L, LocalDate.of(2026, 1, 15),
                LocalDate.of(2026, 2, 15), 100f, TypeSubscription.MONTHLY);
        Set<Subscription> subscriptions = Collections.singleton(subscription);
        when(subscriptionRepository.findByTypeSubOrderByStartDateAsc(TypeSubscription.MONTHLY))
                .thenReturn(subscriptions);

        // Act
        Set<Subscription> found = subscriptionServices.getSubscriptionByType(TypeSubscription.MONTHLY);

        // Assert
        assertEquals(subscriptions, found);
        verify(subscriptionRepository).findByTypeSubOrderByStartDateAsc(TypeSubscription.MONTHLY);
    }

    @Test
    void addSubscription_setsSemestrialAndAnnualEndDates() {
        // Arrange
        Subscription semestrial = new Subscription(null, LocalDate.of(2026, 1, 15),
                null, 500f, TypeSubscription.SEMESTRIEL);
        Subscription annual = new Subscription(null, LocalDate.of(2026, 1, 15),
                null, 900f, TypeSubscription.ANNUAL);
        when(subscriptionRepository.save(semestrial)).thenReturn(semestrial);
        when(subscriptionRepository.save(annual)).thenReturn(annual);

        // Act
        Subscription savedSemestrial = subscriptionServices.addSubscription(semestrial);
        Subscription savedAnnual = subscriptionServices.addSubscription(annual);

        // Assert
        assertEquals(LocalDate.of(2026, 7, 15), savedSemestrial.getEndDate());
        assertEquals(LocalDate.of(2027, 1, 15), savedAnnual.getEndDate());
    }

    @Test
    void retrieveSubscriptionsByDates_returnsRepositoryList() {
        // Arrange
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);
        Subscription subscription = new Subscription(1L, LocalDate.of(2026, 1, 15),
                LocalDate.of(2026, 2, 15), 100f, TypeSubscription.MONTHLY);
        when(subscriptionRepository.getSubscriptionsByStartDateBetween(start, end))
                .thenReturn(Collections.singletonList(subscription));

        // Act
        List<Subscription> found = subscriptionServices.retrieveSubscriptionsByDates(start, end);

        // Assert
        assertEquals(1, found.size());
        verify(subscriptionRepository).getSubscriptionsByStartDateBetween(start, end);
    }

    @Test
    void retrieveSubscriptions_looksUpTheSkierOfEachExpiredSubscription() {
        // Arrange
        Subscription subscription = new Subscription(1L, LocalDate.of(2026, 1, 15),
                LocalDate.of(2026, 2, 15), 100f, TypeSubscription.MONTHLY);
        Skier skier = new Skier();
        skier.setFirstName("Ada");
        skier.setLastName("Lovelace");
        when(subscriptionRepository.findDistinctOrderByEndDateAsc())
                .thenReturn(Collections.singletonList(subscription));
        when(skierRepository.findBySubscription(subscription)).thenReturn(skier);

        // Act
        subscriptionServices.retrieveSubscriptions();

        // Assert
        verify(skierRepository).findBySubscription(subscription);
    }

    @Test
    void retrieveSubscriptions_doesNothingWhenNothingExpired() {
        // Arrange
        when(subscriptionRepository.findDistinctOrderByEndDateAsc()).thenReturn(Collections.emptyList());

        // Act
        subscriptionServices.retrieveSubscriptions();

        // Assert
        verify(skierRepository, never()).findBySubscription(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void showMonthlyRecurringRevenue_queriesEachSubscriptionType() {
        // Arrange
        when(subscriptionRepository.recurringRevenueByTypeSubEquals(TypeSubscription.MONTHLY)).thenReturn(100f);
        when(subscriptionRepository.recurringRevenueByTypeSubEquals(TypeSubscription.SEMESTRIEL)).thenReturn(600f);
        when(subscriptionRepository.recurringRevenueByTypeSubEquals(TypeSubscription.ANNUAL)).thenReturn(1200f);

        // Act
        subscriptionServices.showMonthlyRecurringRevenue();

        // Assert
        verify(subscriptionRepository).recurringRevenueByTypeSubEquals(TypeSubscription.MONTHLY);
        verify(subscriptionRepository).recurringRevenueByTypeSubEquals(TypeSubscription.SEMESTRIEL);
        verify(subscriptionRepository).recurringRevenueByTypeSubEquals(TypeSubscription.ANNUAL);
    }
}
