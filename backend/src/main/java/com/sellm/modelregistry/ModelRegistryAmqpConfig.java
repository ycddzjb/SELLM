package com.sellm.modelregistry;

import org.springframework.amqp.core.FanoutExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 模型注册表事件交换机声明(fanout,广播给所有 smart-layer 实例)。
 * 仅声明 exchange;消费方(smart-layer / Python)自行声明队列并绑定。
 */
@Configuration
public class ModelRegistryAmqpConfig {

    @Bean
    public FanoutExchange modelRegistryExchange() {
        return new FanoutExchange(ModelRegistryChangePublisher.EXCHANGE, true, false);
    }
}
