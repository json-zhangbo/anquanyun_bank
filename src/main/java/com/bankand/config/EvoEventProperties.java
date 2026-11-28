package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "evo.event")
public class EvoEventProperties {

    /** Java 服务对外地址，EVO 服务器需能访问；monitor = monitorBaseUrl + monitorPath */
    private String monitorBaseUrl = "http://47.92.80.247:8080";
    private String monitorPath = "/sm/report/alarm";
    private String subsystemName = "bankand_alarm";

    public String getMonitorBaseUrl() { return monitorBaseUrl; }
    public void setMonitorBaseUrl(String monitorBaseUrl) { this.monitorBaseUrl = monitorBaseUrl; }

    public String getMonitorPath() { return monitorPath; }
    public void setMonitorPath(String monitorPath) { this.monitorPath = monitorPath; }

    public String getSubsystemName() { return subsystemName; }
    public void setSubsystemName(String subsystemName) { this.subsystemName = subsystemName; }
}
