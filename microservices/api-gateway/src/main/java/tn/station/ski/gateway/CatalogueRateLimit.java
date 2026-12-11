package tn.station.ski.gateway;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import io.github.resilience4j.ratelimiter.*;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.*;
import org.springframework.core.Ordered;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
class CatalogueRateLimit implements GlobalFilter, Ordered {
    private final RateLimiter limiter;
    private final MeterRegistry meters;

    CatalogueRateLimit(MeterRegistry meters, @Value("${skim.resilience.piste-catalogue.limit}") int limit,
                       @Value("${skim.resilience.piste-catalogue.refresh-ms}") long refresh) {
        this.meters = meters;
        limiter = RateLimiter.of("piste-catalogue", RateLimiterConfig.custom()
                .limitForPeriod(limit).limitRefreshPeriod(Duration.ofMillis(refresh)).timeoutDuration(Duration.ZERO).build());
    }

    @Override
    public int getOrder() { return -10; }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        var request = exchange.getRequest();
        if (request.getMethod() != HttpMethod.GET || !"/api/v1/pistes".equals(request.getPath().value()) || limiter.acquirePermission()) {
            return chain.filter(exchange);
        }
        meters.counter("skim.gateway.rate.limited").increment();
        var response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.getHeaders().set("Retry-After", "1");
        var json = "{\"status\":429,\"code\":\"PISTE_RATE_LIMITED\",\"title\":\"Too Many Requests\"}";
        return response.writeWith(Mono.just(response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8))));
    }
}
