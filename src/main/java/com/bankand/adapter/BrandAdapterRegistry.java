package com.bankand.adapter;

import com.bankand.config.SensorMqProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 品牌注册表：按品牌名查找适配器，未知品牌自动使用通用适配器。 */
@Component
public class BrandAdapterRegistry {

    private final Map<String, BrandAdapter> adapters = new ConcurrentHashMap<>();
    private final Map<String, SensorMqProperties.Brand> configsByCode = new ConcurrentHashMap<>();
    private final SensorMqProperties props;
    private final ObjectMapper objectMapper;

    public BrandAdapterRegistry(SensorMqProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        props.getBrands().forEach((code, cfg) -> {
            String displayName = cfg.getName() == null || cfg.getName().isBlank() ? code : cfg.getName();
            configsByCode.put(code, cfg);
            adapters.put(code, new ConfigurableBrandAdapter(displayName, cfg, objectMapper));
        });
    }

    public BrandAdapter get(String brand) {
        String code = props.brandCode(brand);
        return adapters.computeIfAbsent(code,
                k -> new ConfigurableBrandAdapter(brand, new SensorMqProperties.Brand(), objectMapper));
    }

    public SensorMqProperties.Brand config(String brand) {
        return configsByCode.get(props.brandCode(brand));
    }

    public String apiKey(String brand) {
        SensorMqProperties.Brand config = config(brand);
        return config == null ? null : config.getApiKey();
    }
}
