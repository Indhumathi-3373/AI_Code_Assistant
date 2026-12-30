package com.codementor.security;

import com.codementor.config.AppProperties;
import com.codementor.dto.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.Set;

/**
 * CSRF defense-in-depth for cookie-based refresh and logout endpoints.
 * Rejects state-changing requests that present a cross-site Origin header.
 */
@Component
public class OriginValidationFilter extends OncePerRequestFilter {
    private static final Set<String> COOKIE_PROTECTED_PATHS = Set.of(
            "/api/auth/refresh",
            "/api/auth/logout"
    );

    private final String allowedOrigin;
    private final ObjectMapper objectMapper;

    public OriginValidationFilter(AppProperties properties, ObjectMapper objectMapper) {
        this.allowedOrigin = normalizeOrigin(properties.frontendUrl());
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod())
                && COOKIE_PROTECTED_PATHS.contains(request.getRequestURI())) {
            String origin = request.getHeader("Origin");
            if (origin != null && !origin.isBlank() && !allowedOrigin.equalsIgnoreCase(normalizeOrigin(origin))) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getWriter(),
                        ApiErrorResponse.of(403, "INVALID_ORIGIN", "Cross-site request rejected."));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private String normalizeOrigin(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        try {
            URI uri = URI.create(url.trim());
            int port = uri.getPort();
            String portPart = port == -1 ? "" : ":" + port;
            return uri.getScheme() + "://" + uri.getHost() + portPart;
        } catch (IllegalArgumentException ex) {
            return url.trim();
        }
    }
}
