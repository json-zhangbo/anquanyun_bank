package com.bankand.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** EVO 事件专用 RabbitMQ 拓扑：Topic 分流 + 全量审计 + 死信队列 */
@Configuration
public class EvoEventRabbitConfig {

    @Value("${app.rabbitmq.evo.exchange}") private String exchange;
    @Value("${app.rabbitmq.evo.alarm-queue}") private String alarmQueue;
    @Value("${app.rabbitmq.evo.alarm-routing}") private String alarmRouting;
    @Value("${app.rabbitmq.evo.state-queue}") private String stateQueue;
    @Value("${app.rabbitmq.evo.state-routing}") private String stateRouting;
    @Value("${app.rabbitmq.evo.audit-queue}") private String auditQueue;
    @Value("${app.rabbitmq.evo.audit-routing}") private String auditRouting;
    @Value("${app.rabbitmq.evo.dlx-exchange}") private String dlxExchange;
    @Value("${app.rabbitmq.evo.dlq-queue}") private String dlqQueue;
    @Value("${app.rabbitmq.evo.dlq-routing}") private String dlqRouting;

    @Bean
    public TopicExchange evoEventExchange() {
        return new TopicExchange(exchange, true, false);
    }

    /** 主队列统一带死信转发 */
    private Queue durableWithDlx(String name) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", dlxExchange)
                .withArgument("x-dead-letter-routing-key", dlqRouting)
                .withArgument("x-message-ttl", 60000)
                .build();
    }

    @Bean public Queue evoAlarmQueue() { return durableWithDlx(alarmQueue); }
    @Bean public Queue evoStateQueue() { return durableWithDlx(stateQueue); }
    @Bean public Queue evoAuditQueue() { return durableWithDlx(auditQueue); }

    @Bean public Binding evoAlarmBinding() { return BindingBuilder.bind(evoAlarmQueue()).to(evoEventExchange()).with(alarmRouting); }
    @Bean public Binding evoStateBinding() { return BindingBuilder.bind(evoStateQueue()).to(evoEventExchange()).with(stateRouting); }
    @Bean public Binding evoAuditBinding() { return BindingBuilder.bind(evoAuditQueue()).to(evoEventExchange()).with(auditRouting); }

    @Bean public DirectExchange evoDlxExchange() { return new DirectExchange(dlxExchange, true, false); }
    @Bean public Queue evoDlqQueue() { return QueueBuilder.durable(dlqQueue).build(); }
    @Bean public Binding evoDlqBinding() { return BindingBuilder.bind(evoDlqQueue()).to(evoDlxExchange()).with(dlqRouting); }
}
