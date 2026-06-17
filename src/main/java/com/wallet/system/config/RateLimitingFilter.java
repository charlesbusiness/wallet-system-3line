package com.wallet.system.config;

import com.wallet.system.security.JwtTokenProvider;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RateLimitingFilter extends OncePerRequestFilter {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    private final int transferCapacity;
    private final int transferRefillPerMinute;
    private final int defaultCapacity;
    private final int defaultRefillPerMinute;
    private final JwtTokenProvider jwtTokenProvider;

    public RateLimitingFilter(
            int transferCapacity,
            int transferRefillPerMinute,
            int defaultCapacity,
            int defaultRefillPerMinute,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.transferCapacity = transferCapacity;
        this.transferRefillPerMinute = transferRefillPerMinute;
        this.defaultCapacity = defaultCapacity;
        this.defaultRefillPerMinute = defaultRefillPerMinute;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String key = resolveBucketKey(request);

        Bucket bucket = buckets.computeIfAbsent(key, k -> createBucket(request));

        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
        } else {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
        }
    }

    private String resolveBucketKey(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtTokenProvider.validateToken(token)) {
                return jwtTokenProvider.getEmailFromToken(token);
            }
        }
        return request.getRemoteAddr();
    }

    private Bucket createBucket(HttpServletRequest request) {
        String path = request.getRequestURI();

        Bandwidth limit;
        if (path.contains("/wallet/transfer")) {
            limit = Bandwidth.classic(transferCapacity, Refill.greedy(transferRefillPerMinute, Duration.ofMinutes(1)));
        } else {
            limit = Bandwidth.classic(defaultCapacity, Refill.greedy(defaultRefillPerMinute, Duration.ofMinutes(1)));
        }

        return Bucket.builder().addLimit(limit).build();
    }
}
