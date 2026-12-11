package tn.station.ski.registration;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RegistrationOutboxTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final RegistrationStore store = mock(RegistrationStore.class);
    private final CommandGateway commands = mock(CommandGateway.class);
    private final RegistrationOutbox outbox = new RegistrationOutbox(jdbc, store, commands);
    private final Registration registration = new Registration(4, 1, 2L, "2026-W40", "CONFIRMED");

    @Test
    void removesTheEntryOnlyAfterAxonAcknowledgesDelivery() {
        when(jdbc.queryForList(startsWith("SELECT registration_id"), eq(Long.class))).thenReturn(List.of(4L));
        when(store.row(4)).thenReturn(registration);
        var command = new RegistrationAggregate.RecordRegistration("4", registration);
        when(commands.send(command))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Axon offline")))
                .thenReturn(CompletableFuture.completedFuture(null));

        outbox.dispatch();
        verify(jdbc, never()).update(startsWith("DELETE"), anyLong());

        outbox.dispatch();
        var order = inOrder(commands, jdbc);
        order.verify(commands, times(2)).send(command);
        order.verify(jdbc).update("DELETE FROM registration_outbox WHERE registration_id=?", 4L);
    }

    @Test
    void emptyOutboxDoesNotContactAxonOrLoadRegistrations() {
        when(jdbc.queryForList(startsWith("SELECT registration_id"), eq(Long.class))).thenReturn(List.of());
        outbox.dispatch();
        verifyNoInteractions(commands, store);
    }
}
