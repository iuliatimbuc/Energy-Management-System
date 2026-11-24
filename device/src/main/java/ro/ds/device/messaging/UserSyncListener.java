package ro.ds.device.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import ro.ds.device.config.RabbitConfig;
import ro.ds.device.service.DeviceService;

// Consuma evenimentele de sincronizare despre useri (coada sync.device-service)
@Component
public class UserSyncListener {

    private final DeviceService service;
    private final ObjectMapper mapper;

    public UserSyncListener(DeviceService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @RabbitListener(queues = RabbitConfig.DEVICE_SYNC_QUEUE)
    public void onUserEvent(String json) throws Exception {
        System.out.println("[SYNC] received: " + json);
        JsonNode event = mapper.readTree(json);
        String type = event.get("type").asText();
        long userId = event.get("userId").asLong();

        switch (type) {
            case "USER_CREATED" -> service.addUser(userId);              // salveaza id-ul in tabela users
            case "USER_DELETED" -> service.unassignAllFromUser(userId);  // elibereaza device-urile + sterge copia
            default -> System.out.println("[SYNC] ignored event type: " + type);
        }
    }
}