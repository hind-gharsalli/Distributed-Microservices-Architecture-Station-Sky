package tn.station.ski.gateway;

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

    private HttpStatus status(MockServerHttpRequest.BaseBuilder<?> request) {
        var exchange = MockServerWebExchange.from(request.build());
        boundary.filter(exchange, accepted -> {
            accepted.getResponse().setStatusCode(HttpStatus.NO_CONTENT);
            return Mono.empty();
        }).block();
        return HttpStatus.valueOf(exchange.getResponse().getStatusCode().value());
    }
}
