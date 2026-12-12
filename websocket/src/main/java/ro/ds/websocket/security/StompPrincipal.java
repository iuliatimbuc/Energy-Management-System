package ro.ds.websocket.security;

import java.security.Principal;

/** name = userId (din JWT) -> convertAndSendToUser(userId, ...) ajunge doar la acest user */
public record StompPrincipal(String userId, String username, String role) implements Principal {
    @Override
    public String getName() {
        return userId;
    }
}