package ro.ds.monitoring.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import ro.ds.monitoring.config.RabbitConfig;
import ro.ds.monitoring.service.MonitoringService;

// consuma evenimentele despre device-uri (coada sync.monitoring)
@Component
public class DeviceSyncListener {

    private final MonitoringService service;
    private final ObjectMapper mapper;

    public DeviceSyncListener(MonitoringService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @RabbitListener(queues = RabbitConfig.MONITORING_SYNC_QUEUE)
    public void onDeviceEvent(String json) throws Exception {
        System.out.println("[SYNC] received: " + json);
        JsonNode e = mapper.readTree(json);
        String type = e.get("type").asText();
        long deviceId = e.get("deviceId").asLong();

        switch (type) {
            case "DEVICE_CREATED", "DEVICE_UPDATED" -> service.saveDevice(
                    deviceId,
                    e.hasNonNull("userId") ? e.get("userId").asLong() : null,
                    e.hasNonNull("name") ? e.get("name").asText() : null,
                    e.hasNonNull("maxConsumption") ? e.get("maxConsumption").asDouble() : null);
            case "DEVICE_DELETED" -> service.deleteDevice(deviceId);
            default -> System.out.println("[SYNC] ignored event type: " + type);
        }
    }
}