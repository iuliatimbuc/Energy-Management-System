package ro.ds.websocket.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 *  CONNECT   -> tokenul JWT trebuie sa fie valid
 *  SUBSCRIBE -> doar /user/queue/... (ale lui); /topic/admin/** doar pentru ADMIN
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {

    private final SecretKey key;

    public StompAuthInterceptor(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        // verifica cine se conecteaza
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer "))
                throw new IllegalArgumentException("Missing token");
            try {
                Claims c = Jwts.parser().verifyWith(key).build()
                        .parseSignedClaims(header.substring(7)).getPayload();
                String userId = String.valueOf(c.get("userId", Number.class).longValue());
                accessor.setUser(new StompPrincipal(userId, c.getSubject(), c.get("role", String.class)));
                System.out.println("[WS] connected user " + userId + " (" + c.get("role") + ")");
            } catch (JwtException | IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid token");
            }
        }

        // verifica destinatia
        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String dest = accessor.getDestination();
            if (!(accessor.getUser() instanceof StompPrincipal p) || dest == null)
                throw new IllegalArgumentException("Not authenticated");
            boolean allowed = dest.startsWith("/user/queue/")
                    || (dest.startsWith("/topic/admin/") && "ADMIN".equals(p.role()));
            if (!allowed) throw new IllegalArgumentException("Subscription to " + dest + " not allowed");
        }
        return message;
    }
}