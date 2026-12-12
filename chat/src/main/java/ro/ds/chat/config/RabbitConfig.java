package ro.ds.chat.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // chat-service publica aici fiecare mesaj; websocket-service il livreaza in timp real
    public static final String CHAT_EXCHANGE = "chat.exchange";
    public static final String CHAT_KEY = "chat.message";

    @Bean
    public TopicExchange chatExchange() {
        return new TopicExchange(CHAT_EXCHANGE);
    }
}