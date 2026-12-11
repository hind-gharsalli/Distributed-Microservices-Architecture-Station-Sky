package tn.station.ski.skiers;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.*;
import io.github.resilience4j.retry.*;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

@Component
class PisteCatalogue {
    private final PisteClient client;
    private final Retry retry;
    private final CircuitBreaker breaker;

    PisteCatalogue(PisteClient client, MeterRegistry meters,
                   @Value("${skim.resilience.piste.retry-attempts}") int attempts,
                   @Value("${skim.resilience.piste.retry-delay-ms}") long retryDelay,
                   @Value("${skim.resilience.piste.failure-threshold}") float failureThreshold,
                   @Value("${skim.resilience.piste.open-wait-ms}") long openWait) {
        this.client = client;
        retry = Retry.of("piste-directory", RetryConfig.custom().maxAttempts(attempts)
                .waitDuration(Duration.ofMillis(retryDelay)).retryExceptions(DirectoryUnavailable.class).build());
        breaker = CircuitBreaker.of("piste-directory", CircuitBreakerConfig.custom()
                .slidingWindowSize(4).minimumNumberOfCalls(4).failureRateThreshold(failureThreshold)
                .waitDurationInOpenState(Duration.ofMillis(openWait)).permittedNumberOfCallsInHalfOpenState(1)
                .ignoreExceptions(ErrorResponseException.class).recordExceptions(DirectoryUnavailable.class).build());
        retry.getEventPublisher().onRetry(e -> meters.counter("skim.piste.retry").increment());
        breaker.getEventPublisher().onStateTransition(e -> meters.counter("skim.piste.breaker.transition",
                "state", e.getStateTransition().getToState().name()).increment());
        breaker.getEventPublisher().onCallNotPermitted(e -> meters.counter("skim.piste.breaker.rejected").increment());
    }

    void requireActive(long id) {
        try {
            breaker.executeSupplier(() -> retry.executeSupplier(() -> read(id)));
        } catch (DirectoryUnavailable | CallNotPermittedException ex) {
            throw unavailable();
        }
    }

    private PisteClient.PisteState read(long id) {
        PisteClient.PisteState piste;
        try {
            piste = client.findById(id);
        } catch (FeignException ex) {
            if (ex.status() == 404) {
                throw problem(HttpStatus.NOT_FOUND, "PISTE_NOT_FOUND", "La piste demandée n’existe pas");
            }
            throw new DirectoryUnavailable();
        }
        if (piste == null || !Long.valueOf(id).equals(piste.id()) || piste.archived() == null) {
            throw new DirectoryUnavailable();
        }
        if (piste.archived()) {
            throw problem(HttpStatus.CONFLICT, "PISTE_ARCHIVED", "La piste demandée est archivée");
        }
        return piste;
    }

    private static class DirectoryUnavailable extends RuntimeException {}

    private ErrorResponseException unavailable() {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "PISTE_UNAVAILABLE", "Le catalogue Pistes est indisponible");
    }

    private ErrorResponseException problem(HttpStatus status, String code, String detail) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("code", code);
        return new ErrorResponseException(status, body, null);
    }
}
