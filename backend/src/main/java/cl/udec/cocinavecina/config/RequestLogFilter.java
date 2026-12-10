package cl.udec.cocinavecina.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Registra cada solicitud HTTP al terminar. No se escribe la query string porque puede traer tokens
 * (por ejemplo {@code /v1/auth/verify?token=...}).
 */
@Slf4j
@Component
@ConditionalOnWebApplication
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLogFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(
        @NonNull HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain chain
    )
        throws ServletException, IOException {
        final long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            final long millis = (System.nanoTime() - start) / 1_000_000;
            final String path = request.getRequestURI();
            if ("/actuator/health".equals(path)) {
                log.debug("{} {} -> {} ({} ms)", request.getMethod(), path, response.getStatus(), millis);
            } else {
                log.info(
                    "{} {} -> {} ({} ms) desde {}",
                    request.getMethod(), path, response.getStatus(), millis, request.getRemoteAddr()
                );
            }
        }
    }
}
