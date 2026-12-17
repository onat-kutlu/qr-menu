package com.qrmenu.common.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qrmenu.common.util.ClientIpResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int SECONDS_PER_MINUTE = 60;
    private static final int REDIS_RETRY_SECONDS = 30;
    private static final String DEFAULT_LANGUAGE = "default";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.security.trusted-proxies:" + ClientIpResolver.DEFAULT_TRUSTED_PROXIES + "}")
    private String trustedProxies = ClientIpResolver.DEFAULT_TRUSTED_PROXIES;

    @Value("${app.rate-limit.login-requests-per-window:5}")
    private int loginRequestsPerWindow = 5;

    @Value("${app.rate-limit.login-window-minutes:1}")
    private int loginWindowMinutes = 1;

    @Value("${app.rate-limit.public-requests-per-minute:60}")
    private int publicRequestsPerMinute = 60;

    @Value("${app.rate-limit.pdf-requests-per-minute:10}")
    private int pdfRequestsPerMinute = 10;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        HttpServletRequest requestForChain = request;
        String clientKey = ClientIpResolver.resolve(request, trustedProxies);

        if (clientKey == null || clientKey.isBlank() || path == null || path.isBlank()) {
            filterChain.doFilter(requestForChain, response);
            return;
        }

        int limit = resolveLimit(path);
        int windowSeconds = resolveWindowSeconds(path);
        if (limit == 0) {
            filterChain.doFilter(requestForChain, response);
            return;
        }

        if (isLogin(path)) {
            CachedBodyRequest cachedRequest = new CachedBodyRequest(request);
            requestForChain = cachedRequest;
            request = cachedRequest;
        }

        String requestKey = buildRequestKey(request, path);
        String redisKey = "rate-limit:" + clientKey + ":" + requestKey;

        try {
            Long currentCount = redisTemplate.opsForValue().increment(redisKey);
            if (currentCount == null) {
                writeUnavailable(response);
                return;
            }
            if (currentCount == 1L && !Boolean.TRUE.equals(
                    redisTemplate.expire(redisKey, Duration.ofSeconds(windowSeconds)))) {
                writeUnavailable(response);
                return;
            }

            if (currentCount > limit) {
                response.setStatus(429);
                response.setHeader("Retry-After", Integer.toString(windowSeconds));
                writeError(response, "Too many requests", "RATE_LIMITED");
                return;
            }
        } catch (DataAccessException ex) {
            log.error("Rate-limit Redis is unavailable", ex);
            writeUnavailable(response);
            return;
        }

        filterChain.doFilter(requestForChain, response);
    }

    private int resolveLimit(String path) {
        if (isLogin(path)) {
            return loginRequestsPerWindow;
        }

        if (path.matches("/api/public/menus/[^/]+/pdf")) {
            return pdfRequestsPerMinute;
        }

        if (path.contains("/api/public/") || path.contains("/qr/")) {
            return publicRequestsPerMinute;
        }

        return 0;
    }

    private int resolveWindowSeconds(String path) {
        return isLogin(path) ? Math.max(1, loginWindowMinutes) * SECONDS_PER_MINUTE : SECONDS_PER_MINUTE;
    }

    private String buildRequestKey(HttpServletRequest request, String path) {
        if (isLogin(path)) {
            return "login:email=" + normalizeEmail(readLoginEmail(request));
        }

        if (path.matches("/api/public/menus/[^/]+/(open|pdf)")) {
            String category = path.endsWith("/pdf") ? "pdf" : "open";
            return publicRequestKey(path, category, request);
        }
        if (path.matches("/api/public/menus/[^/]+")) {
            return publicRequestKey(path, "menu", request);
        }
        if (path.matches("/api/public/menus/[^/]+/logo")) {
            return publicRequestKey(path, "logo", request);
        }
        if (path.startsWith("/qr/")) {
            String[] segments = path.split("/");
            String slug = segments.length > 2 ? segments[2] : "unknown";
            return "public:category=qr:slug=" + normalize(slug) + ":lang=" + normalizeLanguage(request);
        }
        return path;
    }

    private String publicRequestKey(String path, String category, HttpServletRequest request) {
        String[] segments = path.split("/");
        String slug = segments.length > 4 ? segments[4] : "unknown";
        return "public:category=" + category + ":slug=" + normalize(slug) + ":lang=" + normalizeLanguage(request);
    }

    private String normalizeLanguage(HttpServletRequest request) {
        String language = request.getParameter("lang");
        return language == null || language.isBlank() ? DEFAULT_LANGUAGE : normalize(language);
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeEmail(String value) {
        return value == null || value.isBlank() ? "unknown" : normalize(value);
    }

    private String readLoginEmail(HttpServletRequest request) {
        try {
            JsonNode body = objectMapper.readTree(request.getInputStream());
            return body != null && body.hasNonNull("email") ? body.get("email").asText() : null;
        } catch (IOException ex) {
            log.debug("Unable to parse login email for rate limiting");
            return null;
        }
    }

    private boolean isLogin(String path) {
        return "/api/auth/login".equals(path);
    }

    private void writeUnavailable(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setHeader("Retry-After", Integer.toString(REDIS_RETRY_SECONDS));
        writeError(response, "Rate limiting is temporarily unavailable", "SERVICE_UNAVAILABLE");
    }

    private void writeError(HttpServletResponse response, String message, String code) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\",\"code\":\"" + code + "\"}");
    }

    private static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        private CachedBodyRequest(HttpServletRequest request) throws IOException {
            super(request);
            body = request.getInputStream().readAllBytes();
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream input = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return input.read();
                }

                @Override
                public boolean isFinished() {
                    return input.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    // The replay stream is always ready.
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }
    }
}
