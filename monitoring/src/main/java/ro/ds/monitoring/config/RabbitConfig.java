package ro.ds.monitoring.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // sync broker
    public static final String SYNC_EXCHANGE = "sync.exchange";
    public static final String MONITORING_SYNC_QUEUE = "sync.monitoring";

    // notificari de supraconsum -> consumate de websocket-service
    public static final String NOTIFICATION_EXCHANGE = "notification.exchange";
    public static final String OVERCONSUMPTION_KEY = "notification.overconsumption";

    @Bean
    public TopicExchange syncExchange() {
        return new TopicExchange(SYNC_EXCHANGE);
    }

    @Bean
    public Queue monitoringSyncQueue() {
        return new Queue(MONITORING_SYNC_QUEUE, true);
    }

    @Bean
    public Binding deviceEventsBinding(Queue monitoringSyncQueue, TopicExchange syncExchange) {
        return BindingBuilder.bind(monitoringSyncQueue).to(syncExchange).with("device.*");
    }

    @Bean
    public Queue ingestQueue(@Value("${monitoring.ingest-queue}") String name) {
        System.out.println("[DATA] this replica consumes from: " + name);
        return new Queue(name, true);
    }

    @Bean
    public TopicExchange notificationExchange() {
        return new TopicExchange(NOTIFICATION_EXCHANGE);
    }
}