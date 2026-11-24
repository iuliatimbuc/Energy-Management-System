package ro.ds.user.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String SYNC_EXCHANGE = "sync.exchange";
    // cozile consumatorilor de evenimente user.*
    public static final String DEVICE_SYNC_QUEUE = "sync.device-service";
    public static final String AUTH_SYNC_QUEUE = "sync.auth-service";

    @Bean
    public TopicExchange syncExchange() {
        return new TopicExchange(SYNC_EXCHANGE);
    }

    @Bean
    public Queue deviceSyncQueue() {
        return new Queue(DEVICE_SYNC_QUEUE, true);
    }

    @Bean
    public Queue authSyncQueue() {
        return new Queue(AUTH_SYNC_QUEUE, true);
    }

    @Bean
    public Binding userEventsBinding(Queue deviceSyncQueue, TopicExchange syncExchange) {
        return BindingBuilder.bind(deviceSyncQueue).to(syncExchange).with("user.*");
    }

    @Bean
    public Binding authUserEventsBinding(Queue authSyncQueue, TopicExchange syncExchange) {
        return BindingBuilder.bind(authSyncQueue).to(syncExchange).with("user.*");
    }
}