package tn.station.ski.gateway;

import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class GatewayBoundary implements WebFilter {
    private static final Set<String> HOSTS = Set.of("127.0.0.1", "localhost", "api-gateway");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var request = exchange.getRequest();
        var destination = request.getURI();
        var origin = request.getHeaders().getOrigin();
        if (destination.getHost() != null && HOSTS.contains(destination.getHost()) &&
                (origin == null || origin.equals(destination.getScheme() + "://" + request.getHeaders().getFirst(HttpHeaders.HOST)))) {
            return chain.filter(exchange);
        }
        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
        return exchange.getResponse().setComplete();
    }
}
