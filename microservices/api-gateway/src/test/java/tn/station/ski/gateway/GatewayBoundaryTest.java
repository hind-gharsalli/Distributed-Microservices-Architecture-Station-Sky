package tn.station.ski.gateway;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayBoundaryTest {
    private final GatewayBoundary boundary = new GatewayBoundary();

    @Test
    void permitsTheComposeProxyAndSameOriginSwagger() {
        assertThat(status(MockServerHttpRequest.get("http://api-gateway:18080/api/v1/pistes")))
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(status(MockServerHttpRequest.post("http://127.0.0.1:18080/api/v1/pistes")
                .header(HttpHeaders.HOST, "127.0.0.1:18080").header(HttpHeaders.ORIGIN, "http://127.0.0.1:18080")))
                .isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void rejectsUnexpectedHostsAndCrossOriginRequestsBeforeRouting() {
        assertThat(status(MockServerHttpRequest.get("http://example.invalid:18080/api/v1/pistes")))
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(MockServerHttpRequest.post("http://127.0.0.1:18080/api/v1/pistes")
                .header(HttpHeaders.HOST, "127.0.0.1:18080").header(HttpHeaders.ORIGIN, "https://example.invalid")))
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void capsTheCatalogueAndLeavesOtherRoutesAvailable() {
        var limiter = new CatalogueRateLimit(new SimpleMeterRegistry(), 5, 60_000);
        for (int request = 0; request < 6; request++) {
            var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/pistes").build());
            limiter.filter(exchange, accepted -> {
                accepted.getResponse().setStatusCode(HttpStatus.OK);
                return Mono.empty();
            }).block();
            assertThat(exchange.getResponse().getStatusCode()).isEqualTo(request < 5 ? HttpStatus.OK : HttpStatus.TOO_MANY_REQUESTS);
        }
        var details = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/pistes/1").build());
        limiter.filter(details, accepted -> {
            accepted.getResponse().setStatusCode(HttpStatus.OK);
            return Mono.empty();
        }).block();
        assertThat(details.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private HttpStatus status(MockServerHttpRequest.BaseBuilder<?> request) {
        var exchange = MockServerWebExchange.from(request.build());
        boundary.filter(exchange, accepted -> {
            accepted.getResponse().setStatusCode(HttpStatus.NO_CONTENT);
            return Mono.empty();
        }).block();
        return HttpStatus.valueOf(exchange.getResponse().getStatusCode().value());
    }
}
