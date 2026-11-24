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

    // data collection broker
    public static final String DATA_EXCHANGE = "data.exchange";
    public static final String MEASUREMENTS_QUEUE = "monitoring.measurements";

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
    public TopicExchange dataExchange() {
        return new TopicExchange(DATA_EXCHANGE);
    }

    @Bean
    public Queue measurementsQueue() {
        return new Queue(MEASUREMENTS_QUEUE, true);
    }

    @Bean
    public Binding measurementsBinding(Queue measurementsQueue, TopicExchange dataExchange,
                                       @Value("${monitoring.subscribe}") String pattern) {
        System.out.println("[DATA] subscribed to " + DATA_EXCHANGE + " with pattern: " + pattern);
        return BindingBuilder.bind(measurementsQueue).to(dataExchange).with(pattern);
    }
}