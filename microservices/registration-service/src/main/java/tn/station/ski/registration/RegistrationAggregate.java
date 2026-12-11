package tn.station.ski.registration;

import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateCreationPolicy;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.modelling.command.CreationPolicy;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
public class RegistrationAggregate {
    @AggregateIdentifier
    private String id;

    protected RegistrationAggregate() {}

    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void record(RecordRegistration command) {
        if (id == null) AggregateLifecycle.apply(new RegistrationConfirmed(command.id(), command.registration()));
    }

    @EventSourcingHandler
    public void on(RegistrationConfirmed event) {
        id = event.id();
    }

    public record RecordRegistration(@TargetAggregateIdentifier String id, Registration registration) {}
    public record RegistrationConfirmed(String id, Registration registration) {}
}
