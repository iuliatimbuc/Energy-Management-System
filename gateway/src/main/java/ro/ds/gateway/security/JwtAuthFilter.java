package ro.ds.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private final SecretKey key;

    public JwtAuthFilter(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest req = exchange.getRequest();
        String path = req.getURI().getPath();

        if (!path.startsWith("/api/") || path.startsWith("/api/auth/")
                || req.getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange);
        }

        // 1. AUTENTIFICARE: exista un token valid?
        String header = req.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return reject(exchange, HttpStatus.UNAUTHORIZED);
        }
        Claims claims;
        try {
            // validare token
            claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(header.substring(7)).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return reject(exchange, HttpStatus.UNAUTHORIZED);   // token invalid sau expirat
        }

        String role = claims.get("role", String.class);
        Long userId = claims.get("userId", Number.class).longValue();

        // 2. AUTORIZARE: are voie sa faca asta?
        if (!"ADMIN".equals(role) && !clientAllowed(req.getMethod(), path, userId)) {
            return reject(exchange, HttpStatus.FORBIDDEN);
        }

        // trimite mai departe cererea, cu identitatea userului in headere
        ServerHttpRequest mutated = req.mutate()
                .header("X-User-Id", String.valueOf(userId))
                .header("X-User-Role", role)
                .header("X-Username", claims.getSubject())
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    // CLIENT: doar GET pe device-urile lui si pe propriul profil
    private boolean clientAllowed(HttpMethod method, String path, Long userId) {
        if (method == HttpMethod.POST) return path.equals("/api/chat/messages");
        if (method != HttpMethod.GET) return false;
        return path.equals("/api/devices/user/" + userId)
                || path.equals("/api/users/" + userId)
                || path.equals("/api/monitoring/user/" + userId)
                || path.startsWith("/api/monitoring/user/" + userId + "/")
                || path.equals("/api/chat/history");
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status) {
        exchange.getResponse().setStatusCode(status);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() { return -1; }   // ruleaza inaintea rutarii
}