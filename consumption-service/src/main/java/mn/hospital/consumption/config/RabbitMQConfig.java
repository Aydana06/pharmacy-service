package mn.hospital.consumption.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * consumption-service нь зөвхөн CONSUMER.
 * stock.consumed.queue-с material.consumed message хүлээж авна.
 * Queue-г энд ч дахин declare хийнэ - RabbitMQ idempotent тул давхардахгүй.
 */
@Configuration
public class RabbitMQConfig {

    private static final String EXCHANGE = "pharmacy.exchange";
    private static final String DLX = "pharmacy.exchange.dlx";
    private static final String QUEUE = "stock.consumed.queue";
    private static final String ROUTING_KEY = "material.consumed";

    @Bean
    public TopicExchange pharmacyExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(DLX).durable(true).build();
    }

    @Bean
    public Queue consumedQueue() {
        return QueueBuilder.durable(QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", ROUTING_KEY + ".dead")
                .withArgument("x-message-ttl", 300_000)
                .build();
    }

    @Bean
    public Queue consumedDlq() {
        return QueueBuilder.durable(ROUTING_KEY + ".dead").build();
    }

    @Bean
    public Binding consumedBinding() {
        return BindingBuilder.bind(consumedQueue())
                .to(pharmacyExchange()).with(ROUTING_KEY);
    }

    @Bean
    public Binding dlqBinding() {
        return BindingBuilder.bind(consumedDlq())
                .to(deadLetterExchange()).with(ROUTING_KEY + ".dead");
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory cf) {
        RabbitTemplate tpl = new RabbitTemplate(cf);
        tpl.setMessageConverter(messageConverter());
        return tpl;
    }
}
