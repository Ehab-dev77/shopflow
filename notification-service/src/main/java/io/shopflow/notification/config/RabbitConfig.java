package io.shopflow.notification.config;

import io.shopflow.common.event.OrderPlacedEvent;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the same topology as the producer. Both sides declaring it means either service can
 * start first, and the declarations are idempotent.
 */
@Configuration
public class RabbitConfig {

    private static final String DEAD_LETTER_EXCHANGE = "shopflow.order.dlx";

    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(OrderPlacedEvent.EXCHANGE, true, false);
    }

    @Bean
    public Queue orderPlacedQueue() {
        return QueueBuilder.durable(OrderPlacedEvent.QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(OrderPlacedEvent.ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding orderPlacedBinding(Queue orderPlacedQueue, TopicExchange orderExchange) {
        return BindingBuilder.bind(orderPlacedQueue).to(orderExchange).with(OrderPlacedEvent.ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
