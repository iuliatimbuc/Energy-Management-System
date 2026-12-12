package ro.ds.websocket.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import ro.ds.websocket.config.RabbitConfig;

import java.nio.charset.StandardCharsets;
import java.util.Map;

// consuma din RabbitMQ si impinge mesajele prin WebSocket catre browser
@Component
public class RabbitToWebSocketBridge {

    private final SimpMessagingTemplate ws;
    private final ObjectMapper mapper;

    public RabbitToWebSocketBridge(SimpMessagingTemplate ws, ObjectMapper mapper) {
        this.ws = ws;
        this.mapper = mapper;
    }

    // alerta de supraconsum -> DOAR proprietarul device-ului
    @RabbitListener(queues = RabbitConfig.NOTIFICATIONS_QUEUE)
    public void onNotification(Message message) throws Exception {
        Map<String, Object> event = read(message);
        Object userId = event.get("userId");
        if (userId == null) return;
        ws.convertAndSendToUser(String.valueOf(userId), "/queue/notifications", event);
        System.out.println("[WS] notification -> user " + userId);
    }

    // mesaj de chat -> clientul conversatiei + toti adminii
    @RabbitListener(queues = RabbitConfig.CHAT_QUEUE)
    public void onChat(Message message) throws Exception {
        Map<String, Object> msg = read(message);
        Object userId = msg.get("userId");
        if (userId != null) ws.convertAndSendToUser(String.valueOf(userId), "/queue/chat", msg);
        // adminii primesc doar conversatia din canalul ADMIN, nu si discutia clientului cu botul
        if ("ADMIN".equals(msg.get("channel"))) ws.convertAndSend("/topic/admin/chat", msg);
        System.out.println("[WS] chat (" + msg.get("sender") + ") -> user " + userId + " + admins");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> read(Message message) throws Exception {
        return mapper.readValue(new String(message.getBody(), StandardCharsets.UTF_8), Map.class);
    }
}