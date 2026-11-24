package ro.ds.device.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import ro.ds.device.config.RabbitConfig;

import java.util.Map;

// Trimite evenimente de sincronizare (JSON)
@Component
public class SyncPublisher {

    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;

    public SyncPublisher(RabbitTemplate rabbit, ObjectMapper mapper) {
        this.rabbit = rabbit;
        this.mapper = mapper;
    }

    public void publish(String routingKey, Map<String, Object> event) {
        try {
            String json = mapper.writeValueAsString(event);
            rabbit.convertAndSend(RabbitConfig.SYNC_EXCHANGE, routingKey, json);
            System.out.println("[SYNC] sent " + routingKey + ": " + json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize sync event", e);
        }
    }
}