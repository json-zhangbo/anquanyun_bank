package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 小盒子数据 MQ 拓扑配置（前缀 box.mq）。 */
@Component
@ConfigurationProperties(prefix = "box.mq")
public class BoxMqProperties {

    private String exchange = "box.data.exchange";
    private String queue = "box.data.queue";
    private String archiveQueue = "box.archive.queue";
    private String routingPrefix = "box";
    private String dlxExchange = "box.dlx";
    private String dlqQueue = "box.dlq";
    private String dlqRouting = "box.dlq";
    private int messageTtlMs = 300000;

    public String getExchange() { return exchange; }
    public void setExchange(String exchange) { this.exchange = exchange; }
    public String getQueue() { return queue; }
    public void setQueue(String queue) { this.queue = queue; }
    public String getArchiveQueue() { return archiveQueue; }
    public void setArchiveQueue(String archiveQueue) { this.archiveQueue = archiveQueue; }
    public String getRoutingPrefix() { return routingPrefix; }
    public void setRoutingPrefix(String routingPrefix) { this.routingPrefix = routingPrefix; }
    public String getDlxExchange() { return dlxExchange; }
    public void setDlxExchange(String dlxExchange) { this.dlxExchange = dlxExchange; }
    public String getDlqQueue() { return dlqQueue; }
    public void setDlqQueue(String dlqQueue) { this.dlqQueue = dlqQueue; }
    public String getDlqRouting() { return dlqRouting; }
    public void setDlqRouting(String dlqRouting) { this.dlqRouting = dlqRouting; }
    public int getMessageTtlMs() { return messageTtlMs; }
    public void setMessageTtlMs(int messageTtlMs) { this.messageTtlMs = messageTtlMs; }
}
