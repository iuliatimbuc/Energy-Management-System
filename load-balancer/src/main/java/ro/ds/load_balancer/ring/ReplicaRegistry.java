package ro.ds.load_balancer.ring;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ro.ds.load_balancer.config.RabbitConfig;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.stream.IntStream;

/**
 * afla cate replici ruleaza si actualizeaza inelul
 */
@Component
public class ReplicaRegistry {

    private final ConsistentHashRing ring;
    private final int configuredReplicas;
    private final boolean autoDetect;
    private final String managementUrl;
    private final String authHeader;
    private final RestClient http = RestClient.create();

    public ReplicaRegistry(ConsistentHashRing ring,
                           @Value("${lb.replicas}") int configuredReplicas,
                           @Value("${lb.auto-detect}") boolean autoDetect,
                           @Value("${lb.management-url}") String managementUrl,
                           @Value("${spring.rabbitmq.username}") String user,
                           @Value("${spring.rabbitmq.password}") String password) {
        this.ring = ring;
        this.configuredReplicas = configuredReplicas;
        this.autoDetect = autoDetect;
        this.managementUrl = managementUrl;
        this.authHeader = "Basic " + Base64.getEncoder()
                .encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    @Scheduled(initialDelay = 2000, fixedDelayString = "${lb.refresh-ms}")
    public void refresh() {
        List<Integer> alive = autoDetect ? detectAliveReplicas() : new ArrayList<>();

        // fara detectare sau nicio replica pornita inca -> folosim valoarea din config
        if (alive.isEmpty()) alive = IntStream.rangeClosed(1, configuredReplicas).boxed().toList();

        if (ring.rebuild(alive)) {
            System.out.println("[LB] monitoring replicas on the ring: " + alive);
        }
    }

    // o singura cerere la RabbitMQ: lista tuturor cozilor (nume + numar de consumatori)
    private List<Integer> detectAliveReplicas() {
        List<Integer> alive = new ArrayList<>();
        try {
            JsonNode queues = http.get()
                    .uri(URI.create(managementUrl + "/api/queues/%2F?columns=name,consumers"))
                    .header(HttpHeaders.AUTHORIZATION, authHeader)
                    .retrieve()
                    .body(JsonNode.class);
            if (queues == null) return alive;
            for (JsonNode q : queues) {
                String name = q.path("name").asText();
                if (name.startsWith(RabbitConfig.INGEST_QUEUE_PREFIX) && q.path("consumers").asInt() > 0) {
                    try {
                        alive.add(Integer.parseInt(name.substring(RabbitConfig.INGEST_QUEUE_PREFIX.length())));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("[LB] could not read replicas from RabbitMQ: " + e.getMessage());
        }
        return alive;
    }
}