package ro.ds.chat.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import ro.ds.chat.config.RabbitConfig;
import ro.ds.chat.dto.ChatMessage;

// trimite mesajul la websocket-service, care il livreaza clientului (userId) si administratorilor
@Component
public class ChatPublisher {

    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;

    public ChatPublisher(RabbitTemplate rabbit, ObjectMapper mapper) {
        this.rabbit = rabbit;
        this.mapper = mapper;
    }

    public void publish(ChatMessage message) {
        try {
            String json = mapper.writeValueAsString(message);
            rabbit.convertAndSend(RabbitConfig.CHAT_EXCHANGE, RabbitConfig.CHAT_KEY, json);
            System.out.println("[CHAT] sent: " + json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize chat message", e);
        }
    }
}