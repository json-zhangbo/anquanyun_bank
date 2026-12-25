package com.bankand.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

/** 最近接入记录的内存缓存，仅用于排查，最多保留 200 条。 */
@Component
public class SensorIngestStore {

    private final ConcurrentLinkedQueue<Map<String, Object>> recent = new ConcurrentLinkedQueue<>();

    public void offer(Map<String, Object> summary) {
        recent.offer(summary);
        while (recent.size() > 200) {
            recent.poll();
        }
    }

    public List<Map<String, Object>> list() {
        return new ArrayList<>(recent);
    }
}
