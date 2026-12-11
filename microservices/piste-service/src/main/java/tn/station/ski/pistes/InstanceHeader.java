package tn.station.ski.pistes;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class InstanceHeader extends OncePerRequestFilter {
    private final String instance;
    InstanceHeader(@Value("${skim.piste-instance:local}") String instance) { this.instance = instance; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getRequestURI().startsWith("/api/v1/pistes")) response.setHeader("X-Skim-Piste-Instance", instance);
        chain.doFilter(request, response);
    }
}
