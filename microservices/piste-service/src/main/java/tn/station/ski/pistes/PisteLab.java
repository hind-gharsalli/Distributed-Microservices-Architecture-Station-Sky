package tn.station.ski.pistes;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Set;

@Hidden
@RestController
@ConditionalOnProperty(name = "skim.demo-faults", havingValue = "true")
class PisteLab extends OncePerRequestFilter {
    private final byte[] token;
    private volatile Fault fault = new Fault("none", Instant.EPOCH);

    PisteLab(@Value("${skim.demo-token}") String token) {
        if (token.isBlank()) throw new IllegalArgumentException("Jeton Demo Lab requis");
        this.token = token.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/internal/lab/piste-fault")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setFault(@RequestHeader("X-Skim-Lab-Token") String provided, @RequestParam String mode) {
        if (!MessageDigest.isEqual(token, provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (!Set.of("slow", "malformed", "none").contains(mode)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        fault = new Fault(mode, Instant.now().plusSeconds(30));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var current = fault;
        if (request.getMethod().equals("GET") && request.getRequestURI().matches("/api/v1/pistes/[0-9]+")
                && Instant.now().isBefore(current.expiresAt())) {
            if (current.mode().equals("malformed")) {
                response.setContentType("application/json");
                response.getWriter().write("{\"unrelated\":true}");
                return;
            }
            if (current.mode().equals("slow")) {
                try {
                    Thread.sleep(6000);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }

    private record Fault(String mode, Instant expiresAt) {}
}
