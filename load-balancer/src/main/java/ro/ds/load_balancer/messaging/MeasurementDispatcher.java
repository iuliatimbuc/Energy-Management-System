package ro.ds.load_balancer.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import ro.ds.load_balancer.config.RabbitConfig;
import ro.ds.load_balancer.ring.ConsistentHashRing;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// consuma TOATE masuratorile din coada centrala si le trimite la replica aleasa prin consistent hashing
@Component
public class MeasurementDispatcher {

    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;
    private final ConsistentHashRing ring;
    private final Map<Integer, AtomicLong> sentPerReplica = new ConcurrentHashMap<>();

    public MeasurementDispatcher(RabbitTemplate rabbit, ObjectMapper mapper, ConsistentHashRing ring) {
        this.rabbit = rabbit;
        this.mapper = mapper;
        this.ring = ring;
    }

    @RabbitListener(queues = RabbitConfig.COLLECTION_QUEUE)
    public void onMeasurement(Message message) throws Exception {
        JsonNode m = mapper.readTree(message.getBody());
        long deviceId = m.get("device_id").asLong();

        // alege replica in functie de device
        int replica = ring.replicaFor("device-" + deviceId);
        String queue = RabbitConfig.ingestQueue(replica);

        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        //pune in coada cu numele si replica
        rabbit.send("", queue, new Message(message.getBody(), props));

        sentPerReplica.computeIfAbsent(replica, k -> new AtomicLong()).incrementAndGet();
        System.out.println("[LB] device " + deviceId + " -> " + queue);
    }

    public Map<Integer, AtomicLong> stats() {
        return sentPerReplica;
    }
}