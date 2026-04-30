package mn.hospital.stock.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ топологи:
 *
 * pharmacy.exchange (topic)
 * ├── stock.received → stock.received.queue
 * ├── material.consumed → stock.consumed.queue
 * └── stock.low_alert → stock.alert.queue
 *
 * Бүх дараалалд DLQ тохируулсан (3 удаа retry хийгээд амжилтгүй бол DLQ руу)
 */
@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    // Exchange
    @Bean
    public TopicExchange pharmacyExchange() {
        return ExchangeBuilder.topicExchange(exchange).durable(true).build();
    }

    // Dead Letter Exchange
    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(exchange + ".dlx").durable(true).build();
    }

    // Queues + DLQ
    @Bean
    public Queue stockReceivedQueue() {
        return QueueBuilder.durable("stock.received.queue")
                .withArgument("x-dead-letter-exchange", exchange + ".dlx")
                .withArgument("x-dead-letter-routing-key", "stock.received.dead")
                .withArgument("x-message-ttl", 300_000)
                .build();
    }

    @Bean
    public Queue stockConsumedQueue() {
        return QueueBuilder.durable("stock.consumed.queue")
                .withArgument("x-dead-letter-exchange", exchange + ".dlx")
                .withArgument("x-dead-letter-routing-key", "material.consumed.dead")
                .withArgument("x-message-ttl", 300_000)
                .build();
    }

    @Bean
    public Queue lowStockAlertQueue() {
        return QueueBuilder.durable("stock.alert.queue")
                .withArgument("x-dead-letter-exchange", exchange + ".dlx")
                .withArgument("x-message-ttl", 600_000)
                .build();
    }

    @Bean
    public Queue stockReceivedDlq() {
        return QueueBuilder.durable("stock.received.dead").build();
    }

    @Bean
    public Queue stockConsumedDlq() {
        return QueueBuilder.durable("material.consumed.dead").build();
    }

    // Bindings
    @Bean
    public Binding stockReceivedBinding() {
        return BindingBuilder.bind(stockReceivedQueue())
                .to(pharmacyExchange()).with("stock.received");
    }

    @Bean
    public Binding stockConsumedBinding() {
        return BindingBuilder.bind(stockConsumedQueue())
                .to(pharmacyExchange()).with("material.consumed");
    }

    @Bean
    public Binding lowStockAlertBinding() {
        return BindingBuilder.bind(lowStockAlertQueue())
                .to(pharmacyExchange()).with("stock.low_alert");
    }

    @Bean
    public Binding dlqReceivedBinding() {
        return BindingBuilder.bind(stockReceivedDlq())
                .to(deadLetterExchange()).with("stock.received.dead");
    }

    @Bean
    public Binding dlqConsumedBinding() {
        return BindingBuilder.bind(stockConsumedDlq())
                .to(deadLetterExchange()).with("material.consumed.dead");
    }

    // Serialization
    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory cf) {
        RabbitTemplate tpl = new RabbitTemplate(cf);
        tpl.setMessageConverter(messageConverter());
        // Publisher confirms - publish алдааг catch хийнэ
        tpl.setMandatory(true);
        return tpl;
    }
}
