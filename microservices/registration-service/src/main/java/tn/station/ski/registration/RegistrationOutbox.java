package tn.station.ski.registration;

import org.axonframework.commandhandling.gateway.CommandGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.concurrent.TimeUnit;

@Component
class RegistrationOutbox {
    private static final Logger log = LoggerFactory.getLogger(RegistrationOutbox.class);

    private final JdbcTemplate jdbc;
    private final RegistrationStore store;
    private final CommandGateway commands;

    RegistrationOutbox(JdbcTemplate jdbc, RegistrationStore store, CommandGateway commands) {
        this.jdbc = jdbc;
        this.store = store;
        this.commands = commands;
    }

    @Scheduled(fixedDelayString = "${skim.outbox-delay-ms:1000}")
    void dispatch() {
        var pending = jdbc.queryForList("SELECT registration_id FROM registration_outbox ORDER BY registration_id LIMIT 50", Long.class);
        for (Long id : pending) {
            try {
                commands.send(new RegistrationAggregate.RecordRegistration(id.toString(), store.row(id))).get(4, TimeUnit.SECONDS);
                jdbc.update("DELETE FROM registration_outbox WHERE registration_id=?", id);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                log.warn("AXON_DELIVERY_PENDING registrationId={} error={}", id, ex.getClass().getSimpleName());
                return;
            }
        }
    }
}
