package ro.ds.device.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String SYNC_EXCHANGE = "sync.exchange";
    public static final String DEVICE_SYNC_QUEUE = "sync.device-service";
    public static final String MONITORING_SYNC_QUEUE = "sync.monitoring";

    @Bean
    public TopicExchange syncExchange() {
        return new TopicExchange(SYNC_EXCHANGE);
    }

    @Bean
    public Queue deviceSyncQueue() {
        return new Queue(DEVICE_SYNC_QUEUE, true);
    }

    @Bean
    public Queue monitoringSyncQueue() {
        return new Queue(MONITORING_SYNC_QUEUE, true);
    }

    // user.created, user.deleted
    @Bean
    public Binding userEventsBinding(Queue deviceSyncQueue, TopicExchange syncExchange) {
        return BindingBuilder.bind(deviceSyncQueue).to(syncExchange).with("user.*");
    }

    // device.created, device.updated, device.deleted
    @Bean
    public Binding deviceEventsBinding(Queue monitoringSyncQueue, TopicExchange syncExchange) {
        return BindingBuilder.bind(monitoringSyncQueue).to(syncExchange).with("device.*");
    }
}