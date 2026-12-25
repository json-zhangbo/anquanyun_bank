package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 小盒子设备图片上传配置（前缀 box.upload）。 */
@Component
@ConfigurationProperties(prefix = "box.upload")
public class BoxUploadProperties {

    private String dir = "/opt/aqyun/images";
    private String urlPrefix = "/uploads/";
    private int maxSizeMb = 10;

    public String getDir() { return dir; }
    public void setDir(String dir) { this.dir = dir; }
    public String getUrlPrefix() { return urlPrefix; }
    public void setUrlPrefix(String urlPrefix) { this.urlPrefix = urlPrefix; }
    public int getMaxSizeMb() { return maxSizeMb; }
    public void setMaxSizeMb(int maxSizeMb) { this.maxSizeMb = maxSizeMb; }
}
