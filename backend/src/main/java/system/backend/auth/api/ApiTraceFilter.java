package system.backend.auth.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiTraceFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(ApiTraceFilter.class);

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String requestId = validRequestId(request.getHeader("X-Request-Id"));
        if (requestId == null) requestId = UUID.randomUUID().toString();
        response.setHeader("X-Request-Id", requestId);
        MDC.put("requestId", requestId);
        long start = System.nanoTime();
        String method = request.getMethod();
        String path = request.getRequestURI();
        log.info("API request started requestId={} method={} path={}", requestId, method, path);
        try {
            chain.doFilter(request, response);
        } catch (ServletException | IOException | RuntimeException ex) {
            log.error("API request failed requestId={} method={} path={} exception={}",
                    requestId, method, path, ex.getClass().getSimpleName());
            throw ex;
        } finally {
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            log.info("API request completed requestId={} method={} path={} status={} durationMs={}",
                    requestId, method, path, response.getStatus(), elapsedMs);
            MDC.remove("requestId");
        }
    }

    private String validRequestId(String value) {
        if (value == null || value.length() != 36) return null;
        try {
            return UUID.fromString(value).toString();
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
