package com.yunji.system.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "rabbitmq")
public class RabbitMQProperties {

    /** 业务交换机（Topic） */
    private String exchange;

    /** 业务队列配置 */
    private List<QueueConfig> queues;

    @Data
    public static class QueueConfig {
        /** 业务队列名 */
        private String name;

        /** 业务 routingKey（绑定到 TopicExchange） */
        private String routingKey;

        /** 队列类型 classic/quorum（可选） */
        private String queueType = "classic";
    }
}
