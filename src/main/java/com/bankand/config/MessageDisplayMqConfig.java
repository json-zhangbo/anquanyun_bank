package com.bankand.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 消息展示专用队列：复用各业务 exchange 的 fan-out 能力复制一份消息。
 * 与业务队列（*.data.queue / *.audit.queue）解耦，展示接口 receive 不会抢走业务消息。
 * 队列设 TTL 与长度上限，避免展示消息无人拉取时无限积压撑爆磁盘。
 */
@Configuration
public class MessageDisplayMqConfig {

    private final MessageDisplayProperties props;

    public MessageDisplayMqConfig(MessageDisplayProperties props) {
        this.props = props;
    }

    /** 展示队列统一策略：TTL 过期 + 超过上限丢弃最旧消息（不流转死信，直接丢弃）。 */
    private Queue displayQueue(String name) {
        return QueueBuilder.durable(name)
                .withArgument("x-message-ttl", props.getMessageTtlMs())
                .withArgument("x-max-length", props.getMaxLength())
                .withArgument("x-overflow", "drop-head")
                .build();
    }

    @Bean
    public Queue messageDisplayBoxQueue() {
        return displayQueue(props.getBoxQueue());
    }

    @Bean
    public Queue messageDisplaySensorQueue() {
        return displayQueue(props.getSensorQueue());
    }

    @Bean
    public Queue messageDisplayEvoQueue() {
        return displayQueue(props.getEvoQueue());
    }

    @Bean
    public Binding messageDisplayBoxBinding(@Qualifier("boxDataExchange") TopicExchange boxDataExchange) {
        return BindingBuilder.bind(messageDisplayBoxQueue()).to(boxDataExchange).with("#");
    }

    @Bean
    public Binding messageDisplaySensorBinding(@Qualifier("sensorDataExchange") TopicExchange sensorDataExchange) {
        return BindingBuilder.bind(messageDisplaySensorQueue()).to(sensorDataExchange).with("#");
    }

    @Bean
    public Binding messageDisplayEvoBinding(@Qualifier("evoEventExchange") TopicExchange evoEventExchange) {
        return BindingBuilder.bind(messageDisplayEvoQueue()).to(evoEventExchange).with("#");
    }
}
