package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 消息展示专用队列配置（前缀 message.display）。 */
@Component
@ConfigurationProperties(prefix = "message.display")
public class MessageDisplayProperties {

    private String boxQueue = "message.display.box.queue";
    private String sensorQueue = "message.display.sensor.queue";
    private String evoQueue = "message.display.evo.queue";
    /** 消息过期时间（毫秒），默认 10 分钟。 */
    private int messageTtlMs = 600000;
    /** 队列最大消息数，超出后 oldest 被丢弃。 */
    private int maxLength = 10000;

    public String getBoxQueue() { return boxQueue; }
    public void setBoxQueue(String boxQueue) { this.boxQueue = boxQueue; }
    public String getSensorQueue() { return sensorQueue; }
    public void setSensorQueue(String sensorQueue) { this.sensorQueue = sensorQueue; }
    public String getEvoQueue() { return evoQueue; }
    public void setEvoQueue(String evoQueue) { this.evoQueue = evoQueue; }
    public int getMessageTtlMs() { return messageTtlMs; }
    public void setMessageTtlMs(int messageTtlMs) { this.messageTtlMs = messageTtlMs; }
    public int getMaxLength() { return maxLength; }
    public void setMaxLength(int maxLength) { this.maxLength = maxLength; }
}
