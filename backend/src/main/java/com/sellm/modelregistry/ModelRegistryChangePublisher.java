package com.sellm.modelregistry;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 模型注册表变更通知:后台改动后广播 {@code model.registry.changed},
 * smart-layer 订阅后即时失效缓存(无需等 TTL)。
 *
 * <p><b>fail-safe</b>:RabbitTemplate 经 ObjectProvider 可选注入——未配 amqp / broker 挂时
 * 发布静默跳过,不阻断后台 CRUD;smart-layer 仍可经 TTL(默认60s)收敛。守"基础设施不可用不阻断业务"。
 */
@Component
public class ModelRegistryChangePublisher {

    static final String EXCHANGE = "sellm.model.registry";
    static final String ROUTING_KEY = "model.registry.changed";

    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;

    public ModelRegistryChangePublisher(ObjectProvider<RabbitTemplate> rabbitTemplateProvider) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
    }

    public void publishChanged() {
        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            return;   // 未装配 amqp → 退化 TTL
        }
        try {
            template.convertAndSend(EXCHANGE, ROUTING_KEY, "changed");
        } catch (Exception e) {
            // broker 不可用 → 静默跳过,不阻断后台 CRUD;smart-layer 经 TTL 收敛
        }
    }
}
