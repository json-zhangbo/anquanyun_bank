package com.bankand.listener;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class MessageListener {

    @RabbitListener(queues = "${app.rabbitmq.queue}")
    public void handle(String message) {
        System.out.println("[Consumer] received: " + message);
    }
}
