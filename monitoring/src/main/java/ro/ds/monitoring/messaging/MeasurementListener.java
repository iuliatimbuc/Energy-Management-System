package ro.ds.monitoring.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import ro.ds.monitoring.config.RabbitConfig;
import ro.ds.monitoring.service.MonitoringService;

import java.nio.charset.StandardCharsets;

// consuma masuratorile publicate de simulator (abonare la data.exchange)
@Component
public class MeasurementListener {

    private final MonitoringService service;
    private final ObjectMapper mapper;

    public MeasurementListener(MonitoringService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @RabbitListener(queues = RabbitConfig.MEASUREMENTS_QUEUE)
    public void onMeasurement(Message message) throws Exception {
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        System.out.println("[DATA] received (" + routingKey + "): " + json);   // afisat in consola

        JsonNode m = mapper.readTree(json);
        service.addMeasurement(
                m.get("device_id").asLong(),
                m.get("timestamp").asLong(),
                m.get("measurement_value").asDouble());
    }
}