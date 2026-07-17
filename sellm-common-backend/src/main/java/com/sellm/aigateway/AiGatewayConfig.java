package com.sellm.aigateway;

import com.sellm.anonymizer.Anonymizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 按 {@code sellm.ai.gateway-mode} 装配唯一 {@link AiGateway} Bean:
 * <ul>
 *   <li>inproc(默认)→ {@link DefaultAiGateway}:进程内调 {@link AiModel}(单体/过渡,行为不变)</li>
 *   <li>smartlayer → {@link SmartLayerAiGateway}:经 Python smart-layer 出网(平台收口)</li>
 * </ul>
 * 两种实现都守"脱敏 → 调模型 → 还原、脱敏失败硬阻断"三步红线,业务层只依赖 {@code AiGateway} 接口,无感知。
 */
@Configuration
public class AiGatewayConfig {

    @Bean
    public AiGateway aiGateway(Anonymizer anonymizer, AiModel aiModel, AiProperties props) {
        if ("smartlayer".equalsIgnoreCase(props.getGatewayMode())) {
            return new SmartLayerAiGateway(anonymizer, props.getSmartLayerBaseUrl(), props.getTimeoutSeconds());
        }
        return new DefaultAiGateway(anonymizer, aiModel);
    }
}
