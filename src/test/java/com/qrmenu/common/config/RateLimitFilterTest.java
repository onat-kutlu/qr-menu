package com.qrmenu.common.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class RateLimitFilterTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private RateLimitFilter rateLimitFilter;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.expire(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(java.time.Duration.class))).thenReturn(true);
    }

    @Test
    void shouldReturnTooManyRequestsWhenLimitExceeded() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/sunset-cafe");
        request.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = (req, res) -> {
            throw new AssertionError("filter chain should not be called when request is throttled");
        };

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(61L);

        rateLimitFilter.doFilter(request, response, filterChain);

        assertEquals(429, response.getStatus());
        assertEquals("60", response.getHeader("Retry-After"));
    }

    @Test
    void shouldAllowRequestWhenUnderLimit() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/sunset-cafe");
        request.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = (req, res) -> { };

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(5L);

        rateLimitFilter.doFilter(request, response, filterChain);

        assertEquals(200, response.getStatus());
        verify(valueOperations).increment(anyString());
    }

    @Test
    void shouldUseForwardedClientIpForRateLimitKey() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/sunset-cafe");
        request.setRemoteAddr("172.20.0.5");
        request.addHeader("X-Real-IP", "203.0.113.42");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = (req, res) -> { };

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L);

        rateLimitFilter.doFilter(request, response, filterChain);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).increment(keyCaptor.capture());
        assertTrue(keyCaptor.getValue().startsWith("rate-limit:203.0.113.42:"));
    }

    @Test
    void shouldIgnoreVisitIdWhenBuildingPdfRateLimitKey() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/sunset-cafe/pdf");
        request.setRemoteAddr("127.0.0.1");
        request.addParameter("lang", "tr");
        request.setQueryString("lang=tr&visitId=random-value");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = (req, res) -> { };

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L);

        rateLimitFilter.doFilter(request, response, filterChain);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).increment(keyCaptor.capture());
        assertTrue(keyCaptor.getValue().contains("public:category=pdf:slug=sunset-cafe:lang=tr"));
        assertTrue(!keyCaptor.getValue().contains("random-value"));
    }

    @Test
    void shouldNotTrustForwardedHeadersFromDirectClients() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/sunset-cafe");
        request.setRemoteAddr("198.51.100.20");
        request.addHeader("X-Real-IP", "203.0.113.42");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L);

        rateLimitFilter.doFilter(request, response, (req, res) -> { });

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).increment(keyCaptor.capture());
        assertTrue(keyCaptor.getValue().startsWith("rate-limit:198.51.100.20:"));
    }

    @Test
    void shouldRateLimitLoginByTrustedClientAndNormalizedEmail() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("172.20.0.5");
        request.addHeader("X-Real-IP", "203.0.113.42");
        request.setContent("{\"email\":\"  User@Example.COM  \",\"password\":\"secret\"}".getBytes(
                java.nio.charset.StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L);

        rateLimitFilter.doFilter(request, response, (req, res) -> {
            String replayedBody = new String(((HttpServletRequest) req).getInputStream().readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(replayedBody.contains("secret"));
        });

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).increment(keyCaptor.capture());
        assertTrue(keyCaptor.getValue().contains("203.0.113.42:login:email=user@example.com"));
    }

    @Test
    void shouldUseNormalizedPublicCategorySlugAndLanguage() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/Sunset-Cafe/open");
        request.setRemoteAddr("127.0.0.1");
        request.addParameter("lang", "TR");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L);

        rateLimitFilter.doFilter(request, response, (req, res) -> { });

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).increment(keyCaptor.capture());
        assertTrue(keyCaptor.getValue().contains(
                "public:category=open:slug=sunset-cafe:lang=tr"));
    }

    @Test
    void shouldFailClosedWhenRateLimitRedisIsUnavailable() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/sunset-cafe");
        request.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString()))
                .thenThrow(new RedisConnectionFailureException("redis unavailable"));

        rateLimitFilter.doFilter(request, response, (req, res) ->
                org.junit.jupiter.api.Assertions.fail("Redis failure must not reach the controller"));

        assertEquals(503, response.getStatus());
        assertEquals("30", response.getHeader("Retry-After"));
        assertTrue(response.getContentAsString().contains("SERVICE_UNAVAILABLE"));
    }

    @Test
    void shouldNotRateLimitPrivateEndpoints() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/dashboard");
        request.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = (req, res) -> { };

        rateLimitFilter.doFilter(request, response, filterChain);

        assertEquals(200, response.getStatus());
        verifyNoInteractions(redisTemplate, valueOperations);
    }
}
