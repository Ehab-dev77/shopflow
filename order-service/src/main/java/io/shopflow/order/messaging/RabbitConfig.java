package io.shopflow.order.messaging;

import io.shopflow.common.event.OrderPlacedEvent;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    static final String DEAD_LETTER_EXCHANGE = "shopflow.order.dlx";
    static final String DEAD_LETTER_QUEUE = "shopflow.order.placed.dlq";

    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(OrderPlacedEvent.EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange orderDeadLetterExchange() {
        return new TopicExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    /**
     * The notification queue is declared here as well as in the consumer, so the producer can
     * publish before the consumer has ever started without losing messages.
     */
    @Bean
    public Queue orderPlacedQueue() {
        return QueueBuilder.durable(OrderPlacedEvent.QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(OrderPlacedEvent.ROUTING_KEY)
                .build();
    }

    /** Messages a consumer rejects land here instead of being dropped or redelivered forever. */
    @Bean
    public Queue orderPlacedDeadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding orderPlacedBinding(Queue orderPlacedQueue, TopicExchange orderExchange) {
        return BindingBuilder.bind(orderPlacedQueue).to(orderExchange).with(OrderPlacedEvent.ROUTING_KEY);
    }

    @Bean
    public Binding orderPlacedDeadLetterBinding(Queue orderPlacedDeadLetterQueue,
                                                TopicExchange orderDeadLetterExchange) {
        return BindingBuilder.bind(orderPlacedDeadLetterQueue)
                .to(orderDeadLetterExchange)
                .with(OrderPlacedEvent.ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        // JSON on the wire keeps the contract readable and language-independent.
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                        MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setMandatory(true);
        return template;
    }
}
