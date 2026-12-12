package ro.ds.monitoring.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ro.ds.monitoring.config.RabbitConfig;
import ro.ds.monitoring.model.MonitoredDevice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

// toate replicile monitoring publica in aceeasi coada; websocket-service le consuma
@Component
public class NotificationPublisher {

    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;
    private final String replicaId;

    public NotificationPublisher(RabbitTemplate rabbit, ObjectMapper mapper,
                                 @Value("${monitoring.replica-id}") String replicaId) {
        this.rabbit = rabbit;
        this.mapper = mapper;
        this.replicaId = replicaId;
    }

    public void overconsumption(MonitoredDevice d, LocalDateTime hourStart, double total) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "OVERCONSUMPTION");
        event.put("userId", d.getUserId());
        event.put("deviceId", d.getId());
        event.put("deviceName", d.getName());
        event.put("hourStart", hourStart.toString());
        event.put("energy", Math.round(total * 1000) / 1000.0);
        event.put("maxConsumption", d.getMaxConsumption());
        event.put("replica", replicaId);
        event.put("timestamp", System.currentTimeMillis());
        try {
            String json = mapper.writeValueAsString(event);
            rabbit.convertAndSend(RabbitConfig.NOTIFICATION_EXCHANGE, RabbitConfig.OVERCONSUMPTION_KEY, json);
            System.out.println("[ALERT] sent: " + json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize notification", e);
        }
    }
}