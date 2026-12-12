package ro.ds.load_balancer.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ro.ds.load_balancer.messaging.MeasurementDispatcher;
import ro.ds.load_balancer.ring.ConsistentHashRing;

import java.util.Map;

// http://localhost:8085/lb/status
@RestController
public class StatusController {

    private final ConsistentHashRing ring;
    private final MeasurementDispatcher dispatcher;

    public StatusController(ConsistentHashRing ring, MeasurementDispatcher dispatcher) {
        this.ring = ring;
        this.dispatcher = dispatcher;
    }

    @GetMapping("/lb/status")
    public Map<String, Object> status() {
        return Map.of("replicas", ring.replicas(), "messagesSentPerReplica", dispatcher.stats());
    }

    @GetMapping("/lb/route/{deviceId}")
    public Map<String, Object> route(@PathVariable long deviceId) {
        return Map.of("deviceId", deviceId, "replica", ring.replicaFor("device-" + deviceId));
    }
}