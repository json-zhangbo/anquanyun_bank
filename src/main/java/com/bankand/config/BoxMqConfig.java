package com.bankand.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 小盒子数据 MQ 拓扑：Topic 分流 + 业务处理 + 全量归档 + 死信。 */
@Configuration
public class BoxMqConfig {

    private final BoxMqProperties props;

    public BoxMqConfig(BoxMqProperties props) {
        this.props = props;
    }

    @Bean
    public TopicExchange boxDataExchange() {
        return new TopicExchange(props.getExchange(), true, false);
    }

    @Bean
    public Queue boxDataQueue() {
        return QueueBuilder.durable(props.getQueue())
                .withArgument("x-dead-letter-exchange", props.getDlxExchange())
                .withArgument("x-dead-letter-routing-key", props.getDlqRouting())
                .withArgument("x-message-ttl", props.getMessageTtlMs())
                .build();
    }

    @Bean
    public Queue boxArchiveQueue() {
        return QueueBuilder.durable(props.getArchiveQueue()).build();
    }

    @Bean
    public Binding boxDataBinding() {
        return BindingBuilder.bind(boxDataQueue())
                .to(boxDataExchange()).with(props.getRoutingPrefix() + ".#");
    }

    @Bean
    public Binding boxArchiveBinding() {
        return BindingBuilder.bind(boxArchiveQueue())
                .to(boxDataExchange()).with(props.getRoutingPrefix() + ".#");
    }

    @Bean
    public DirectExchange boxDlxExchange() {
        return new DirectExchange(props.getDlxExchange(), true, false);
    }

    @Bean
    public Queue boxDlqQueue() {
        return QueueBuilder.durable(props.getDlqQueue()).build();
    }

    @Bean
    public Binding boxDlqBinding() {
        return BindingBuilder.bind(boxDlqQueue()).to(boxDlxExchange()).with(props.getDlqRouting());
    }
}
