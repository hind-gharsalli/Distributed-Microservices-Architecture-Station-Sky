package tn.station.ski.registration;

import feign.FeignException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class RegistrationTest {
    @Test
    void validatesIsoWeekAgainstItsYear() {
        assertThat(IsoWeek.parse("2020-W53").week()).isEqualTo(53);
        assertThatThrownBy(() -> IsoWeek.parse("2021-W53")).isInstanceOf(RegistrationProblem.class);
        assertThatThrownBy(() -> IsoWeek.parse("0000-W01")).isInstanceOf(RegistrationProblem.class);
    }

    @Test
    void appliesTheOriginalAgeAndCapacityRules() {
        assertThat(RegistrationRules.capacity("INDIVIDUAL", "CHILD")).isEqualTo(Integer.MAX_VALUE);
        assertThat(RegistrationRules.capacity("COLLECTIVE_CHILDREN", "CHILD")).isEqualTo(6);
        assertThat(RegistrationRules.capacity("COLLECTIVE_ADULT", "ADULT")).isEqualTo(6);
        assertThatThrownBy(() -> RegistrationRules.capacity("COLLECTIVE_CHILDREN", "ADULT"))
                .isInstanceOf(RegistrationProblem.class);
    }

    @Test
    void replaysBeforeCallingRemoteDirectories() {
        var store = mock(RegistrationStore.class);
        var skiers = mock(SkierDirectory.class);
        var school = mock(SchoolDirectory.class);
        var expected = new Registration(4, 1, 2L, "2026-W40", "CONFIRMED");
        when(store.replay(eq("key"), anyString())).thenReturn(Optional.of(expected));
        var clock = Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC);
        assertThat(new RegistrationService(store, skiers, school, clock).confirm("key", 1, 2, "2026-W40", null))
                .isEqualTo(expected);
        verifyNoInteractions(skiers, school);
    }

    @Test
    void readsTheAgeAtTheStationDateAndUsesTheCollectiveCapacity() {
        var store = mock(RegistrationStore.class);
        var skiers = mock(SkierDirectory.class);
        var school = mock(SchoolDirectory.class);
        when(store.replay(anyString(), anyString())).thenReturn(Optional.empty());
        when(skiers.eligibility(1, LocalDate.of(2026, 12, 11))).thenReturn(new SkierDirectory.Eligibility(true, "ADULT"));
        when(school.policy(2)).thenReturn(new SchoolDirectory.Policy(true, "COLLECTIVE_ADULT", "SKI"));
        var clock = Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC);
        new RegistrationService(store, skiers, school, clock).confirm("key", 1, 2, "2027-W01", null);
        verify(store).confirm(eq("key"), anyString(), eq(1L), eq(2L), eq(new IsoWeek(2027, 1)), isNull(), eq(6));
    }

    @Test
    void aMissingCourseOrAnUnavailableDirectoryPreventsAReservation() {
        var store = mock(RegistrationStore.class);
        var skiers = mock(SkierDirectory.class);
        var school = mock(SchoolDirectory.class);
        var service = new RegistrationService(store, skiers, school, Clock.systemUTC());
        var missing = mock(FeignException.class);
        var unavailable = mock(FeignException.class);
        when(missing.status()).thenReturn(404);
        when(unavailable.status()).thenReturn(503);
        when(school.policy(2)).thenThrow(missing, unavailable);

        assertThatThrownBy(() -> service.confirm("key", 1, 2, "2027-W01", null))
                .isInstanceOfSatisfying(RegistrationProblem.class, problem -> {
                    assertThat(problem.getStatusCode().value()).isEqualTo(404);
                    assertThat(problem.getBody().getDetail()).isEqualTo("Référence introuvable");
                });
        assertThatThrownBy(() -> service.confirm("key", 1, 2, "2027-W01", null))
                .isInstanceOfSatisfying(RegistrationProblem.class, problem -> {
                    assertThat(problem.getStatusCode().value()).isEqualTo(503);
                    assertThat(problem.getBody().getDetail()).isEqualTo("Référentiel indisponible");
                });
        verify(store, times(2)).replay(eq("key"), anyString());
        verifyNoMoreInteractions(store);
        verifyNoInteractions(skiers);
    }

    @Test
    void recordsOneAxonEventAndIgnoresOutboxRedelivery() {
        var value = new Registration(4, 1, 2L, "2026-W40", "CONFIRMED");
        var command = new RegistrationAggregate.RecordRegistration("4", value);
        var event = new RegistrationAggregate.RegistrationConfirmed("4", value);
        new AggregateTestFixture<>(RegistrationAggregate.class).givenNoPriorActivity().when(command)
                .expectSuccessfulHandlerExecution().expectEvents(event);
        new AggregateTestFixture<>(RegistrationAggregate.class).given(event).when(command)
                .expectSuccessfulHandlerExecution().expectNoEvents();
    }
}
