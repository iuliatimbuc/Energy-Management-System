package ro.ds.load_balancer.config;

import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class RabbitConfig {

    public static final String DATA_EXCHANGE = "data.exchange";
    public static final String COLLECTION_QUEUE = "device.data.collection";
    public static final String INGEST_QUEUE_PREFIX = "monitoring.ingest.";

    public static String ingestQueue(int replica) {
        return INGEST_QUEUE_PREFIX + replica;
    }

    @Bean
    public TopicExchange dataExchange() {
        return new TopicExchange(DATA_EXCHANGE);
    }

    @Bean
    public Queue collectionQueue() {
        return new Queue(COLLECTION_QUEUE, true);
    }

    @Bean
    public Binding collectionBinding(Queue collectionQueue, TopicExchange dataExchange) {
        return BindingBuilder.bind(collectionQueue).to(dataExchange).with("device.*.measurement");
    }

    // cream de la inceput cozile pentru replicile asteptate, ca sa nu se piarda mesaje
    // daca o replica porneste mai tarziu decat load balancer-ul
    @Bean
    public Declarables ingestQueues(@Value("${lb.replicas}") int replicas) {
        List<Declarable> queues = new ArrayList<>();
        for (int i = 1; i <= replicas; i++) queues.add(new Queue(ingestQueue(i), true));
        return new Declarables(queues);
    }
}