package com.craftsman.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableRabbit
@EnableConfigurationProperties(MqProperties.class)
public class RabbitMqConfig {

    @Bean
    @ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
    public TopicExchange eventExchange(MqProperties properties) {
        return new TopicExchange(properties.getExchange(), true, false);
    }

    @Bean("orderEventQueue")
    @ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
    public Queue orderEventQueue(MqProperties properties) {
        return QueueBuilder.durable(properties.getOrderQueue()).build();
    }

    @Bean("customOrderEventQueue")
    @ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
    public Queue customOrderEventQueue(MqProperties properties) {
        return QueueBuilder.durable(properties.getCustomOrderQueue()).build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
    public Binding mallOrderBinding(
            @Qualifier("orderEventQueue") Queue orderQueue,
            TopicExchange eventExchange,
            MqProperties properties) {
        return BindingBuilder.bind(orderQueue).to(eventExchange).with(properties.getOrderRoutingKey());
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
    public Binding customOrderBinding(
            @Qualifier("customOrderEventQueue") Queue customOrderQueue,
            TopicExchange eventExchange,
            MqProperties properties) {
        return BindingBuilder.bind(customOrderQueue).to(eventExchange).with(properties.getCustomOrderRoutingKey());
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
    public MessageConverter rabbitMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter rabbitMessageConverter) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(rabbitMessageConverter);
        return rabbitTemplate;
    }
}
