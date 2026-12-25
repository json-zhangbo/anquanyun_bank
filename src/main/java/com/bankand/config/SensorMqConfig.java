package com.bankand.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 传感器数据 MQ 拓扑：Topic 分流 + 处理队列 + 全量归档 + 死信队列。 */
@Configuration
public class SensorMqConfig {

    private final SensorMqProperties props;

    public SensorMqConfig(SensorMqProperties props) {
        this.props = props;
    }

    @Bean
    public TopicExchange sensorDataExchange() {
        return new TopicExchange(props.getExchange(), true, false);
    }

    /** 业务处理队列：超时未消费的消息经 DLX 进入 DLQ。 */
    @Bean
    public Queue sensorDataQueue() {
        return QueueBuilder.durable(props.getQueue())
                .withArgument("x-dead-letter-exchange", props.getDlxExchange())
                .withArgument("x-dead-letter-routing-key", props.getDlqRouting())
                .withArgument("x-message-ttl", props.getMessageTtlMs())
                .build();
    }

    /** 全量归档队列：保留所有品牌/类型原始数据，不设 TTL。 */
    @Bean
    public Queue sensorArchiveQueue() {
        return QueueBuilder.durable(props.getArchiveQueue()).build();
    }

    @Bean
    public Binding sensorDataBinding() {
        return BindingBuilder.bind(sensorDataQueue())
                .to(sensorDataExchange()).with(props.getRoutingPrefix() + ".#");
    }

    @Bean
    public Binding sensorArchiveBinding() {
        return BindingBuilder.bind(sensorArchiveQueue())
                .to(sensorDataExchange()).with(props.getRoutingPrefix() + ".#");
    }

    @Bean
    public DirectExchange sensorDlxExchange() {
        return new DirectExchange(props.getDlxExchange(), true, false);
    }

    @Bean
    public Queue sensorDlqQueue() {
        return QueueBuilder.durable(props.getDlqQueue()).build();
    }

    @Bean
    public Binding sensorDlqBinding() {
        return BindingBuilder.bind(sensorDlqQueue())
                .to(sensorDlxExchange()).with(props.getDlqRouting());
    }
}
