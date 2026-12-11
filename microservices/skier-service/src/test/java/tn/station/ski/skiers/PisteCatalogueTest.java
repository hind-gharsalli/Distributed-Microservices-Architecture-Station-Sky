package tn.station.ski.skiers;

import java.util.concurrent.atomic.AtomicInteger;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.web.ErrorResponseException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PisteCatalogueTest {
    @Test
    void retriesInvalidUpstreamDataAndThenOpensTheCircuit() {
        var calls = new AtomicInteger();
        var metrics = new SimpleMeterRegistry();
        var catalogue = new PisteCatalogue(id -> {
                calls.incrementAndGet();
                return null;
        }, metrics, 3, 1, 50, 8000);

        for (int request = 0; request < 5; request++) {
                assertThatThrownBy(() -> catalogue.requireActive(1))
                        .isInstanceOfSatisfying(ErrorResponseException.class,
                                error -> assertThat(error.getStatusCode().value()).isEqualTo(503));
        }
        assertThat(calls.get()).isEqualTo(12);
        assertThat(metrics.counter("skim.piste.retry").count()).isEqualTo(8);
        assertThat(metrics.counter("skim.piste.breaker.rejected").count()).isEqualTo(1);
    }

    @Test
    void aKnownArchivedPisteIsRejectedWithoutRetry() {
        var metrics = new SimpleMeterRegistry();
        var catalogue = new PisteCatalogue(id -> new PisteClient.PisteState(id, true), metrics, 3, 1, 50, 8000);
        assertThatThrownBy(() -> catalogue.requireActive(1))
                    .isInstanceOfSatisfying(ErrorResponseException.class,
                            error -> assertThat(error.getStatusCode().value()).isEqualTo(409));
        assertThat(metrics.find("skim.piste.retry").counter()).isNull();
    }
}
