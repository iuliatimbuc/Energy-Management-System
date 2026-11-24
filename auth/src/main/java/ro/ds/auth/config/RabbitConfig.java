package ro.ds.auth.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String SYNC_EXCHANGE = "sync.exchange";
    // aici primeste auth-service evenimentele despre useri
    public static final String AUTH_SYNC_QUEUE = "sync.auth-service";

    @Bean
    public TopicExchange syncExchange() {
        return new TopicExchange(SYNC_EXCHANGE);
    }

    @Bean
    public Queue authSyncQueue() {
        return new Queue(AUTH_SYNC_QUEUE, true);
    }

    // user.created, user.updated, user.deleted
    @Bean
    public Binding authUserEventsBinding(Queue authSyncQueue, TopicExchange syncExchange) {
        return BindingBuilder.bind(authSyncQueue).to(syncExchange).with("user.*");
    }
}