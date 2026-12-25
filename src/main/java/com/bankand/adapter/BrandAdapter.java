package com.bankand.adapter;

import com.bankand.model.SensorData;
import com.fasterxml.jackson.databind.JsonNode;

/** 将某个品牌的原始报文归一化为 SensorData。 */
public interface BrandAdapter {

    String brand();

    SensorData adapt(JsonNode raw);
}
