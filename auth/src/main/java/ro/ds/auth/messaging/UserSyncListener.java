package ro.ds.auth.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import ro.ds.auth.config.RabbitConfig;
import ro.ds.auth.service.AuthService;

// Consuma evenimentele de sincronizare despre useri (coada sync.auth-service)
@Component
public class UserSyncListener {

    private final AuthService service;
    private final ObjectMapper mapper;

    public UserSyncListener(AuthService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @RabbitListener(queues = RabbitConfig.AUTH_SYNC_QUEUE)
    public void onUserEvent(String json) throws Exception {
        System.out.println("[SYNC] received: " + json);
        JsonNode event = mapper.readTree(json);
        String type = event.get("type").asText();
        long userId = event.get("userId").asLong();

        switch (type) {
            case "USER_CREATED" -> System.out.println("[SYNC] user " + userId + " already has credentials");
            case "USER_UPDATED" -> service.syncUser(userId, event.get("username").asText(), event.get("role").asText());
            case "USER_DELETED" -> service.deleteCredential(userId);
            default -> System.out.println("[SYNC] ignored event type: " + type);
        }
    }
}