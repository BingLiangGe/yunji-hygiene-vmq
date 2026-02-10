package com.yunji.system.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunji.system.config.properties.RabbitMQProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.*;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.annotation.Resource;
import java.util.*;

@Slf4j
@Configuration
public class RabbitMQConfig {

    @Resource
    private RabbitMQProperties properties;

    /**
     * ✅ 只声明业务拓扑：TopicExchange + 业务Queue + Binding
     * ❌ 去掉 DLX / DLQ（死信交换机/死信队列）相关声明与参数
     */
    @Bean
    public Declarables rabbitDeclarables() {
        List<Declarable> declarables = new ArrayList<>();

        // 1) 业务 TopicExchange
        TopicExchange bizExchange = ExchangeBuilder
                .topicExchange(properties.getExchange())
                .durable(true)
                .build();
        declarables.add(bizExchange);

        // 2) 业务队列 + 绑定
        if (properties.getQueues() != null) {
            for (RabbitMQProperties.QueueConfig cfg : properties.getQueues()) {

                // ---- 2.1 业务队列参数（仅保留队列类型等，不再挂 DLX 参数）----
                Map<String, Object> bizArgs = new HashMap<>();

                // 可选：业务队列类型 classic/quorum
                if (cfg.getQueueType() != null && !cfg.getQueueType().trim().isEmpty()) {
                    bizArgs.put("x-queue-type", cfg.getQueueType().trim());
                }

                Queue bizQueue = bizArgs.isEmpty()
                        ? QueueBuilder.durable(cfg.getName()).build()
                        : QueueBuilder.durable(cfg.getName()).withArguments(bizArgs).build();

                // ---- 2.2 业务交换机 -> 业务队列绑定（Topic）----
                Binding bizBinding = BindingBuilder
                        .bind(bizQueue)
                        .to(bizExchange)
                        .with(cfg.getRoutingKey());

                declarables.add(bizQueue);
                declarables.add(bizBinding);

                log.info("[RabbitMQ][DECLARE] bizQueue={}, bindKey={}, bizEx={}",
                        cfg.getName(), cfg.getRoutingKey(), properties.getExchange());
            }
        }

        return new Declarables(declarables);
    }

    /**
     * ✅ JSON 序列化/反序列化
     */
    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);

        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTrustedPackages(
                "com.yunji.hygiene.entity.dto",
                "com.yunji.cabinet.entity.dto",
                "com.yunji"
        );
        converter.setJavaTypeMapper(typeMapper);

        return converter;
    }

    @Bean("manualAckRabbitListenerContainerFactory")
    public SimpleRabbitListenerContainerFactory manualAckRabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            Jackson2JsonMessageConverter converter
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);

        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);

        // 保持不动：异常 reject(requeue=false)
        // ⚠️ 去掉 DLQ 后，这类消息通常会被丢弃（除非你 RabbitMQ 有额外策略兜底）
        factory.setDefaultRequeueRejected(false);

        factory.setMessageConverter(converter);
        return factory;
    }
}
