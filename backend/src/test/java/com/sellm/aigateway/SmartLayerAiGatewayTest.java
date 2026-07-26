package com.sellm.aigateway;

import com.sellm.anonymizer.AnonymizationException;
import com.sellm.anonymizer.AnonymizationResult;
import com.sellm.anonymizer.Anonymizer;
import com.sellm.anonymizer.RegexAnonymizer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class SmartLayerAiGatewayTest {

    private final RegexAnonymizer anonymizer = new RegexAnonymizer();

    /** 子类化 send:不真连网,捕获出网请求体并返回假响应。 */
    private SmartLayerAiGateway gatewayWith(StringBuilder captured, String fakeResp) {
        return new SmartLayerAiGateway(anonymizer, "http://unused", 1) {
            @Override
            protected String send(String path, String jsonBody) {
                captured.append(path).append("|").append(jsonBody);
                return fakeResp;
            }
        };
    }

    @Test
    void 出网请求体只含脱敏占位符不含明文() {
        StringBuilder captured = new StringBuilder();
        SmartLayerAiGateway gateway = gatewayWith(captured, "{\"content\":\"草案\"}");

        gateway.generate(new PromptRequest(
            "请为小明在阳光小学的表现生成报告", List.of("小明"), List.of("阳光小学")));

        // 红线:出网文本不含明文姓名/学校,只有占位符
        assertThat(captured.toString()).doesNotContain("小明").doesNotContain("阳光小学");
        assertThat(captured.toString()).contains("[儿童1]").contains("[学校1]");
        assertThat(captured.toString()).contains("/v1/agents/assessment/invoke");
    }

    @Test
    void 响应在本进程还原为明文() {
        // smart-layer 返回的是占位符文本,Java 侧还原回明文
        StringBuilder captured = new StringBuilder();
        SmartLayerAiGateway gateway = gatewayWith(captured,
            "{\"content\":\"[儿童1]在[学校1]表现良好\"}");

        String result = gateway.generate(new PromptRequest(
            "小明在阳光小学", List.of("小明"), List.of("阳光小学")));

        assertThat(result).contains("小明").contains("阳光小学");
        assertThat(result).doesNotContain("[儿童1]").doesNotContain("[学校1]");
    }

    @Test
    void 脱敏失败硬阻断不外联() {
        StringBuilder captured = new StringBuilder();
        // 脱敏器:对任意输入抛 AnonymizationException,模拟校验未通过
        Anonymizer blocking = new Anonymizer() {
            @Override
            public AnonymizationResult anonymize(String text, List<String> names, List<String> schools) {
                throw new AnonymizationException("残留身份信息");
            }
            @Override
            public String restore(String text, Map<String, String> restoreMap) {
                return text;
            }
        };
        SmartLayerAiGateway gateway = new SmartLayerAiGateway(blocking, "http://unused", 1) {
            @Override
            protected String send(String path, String jsonBody) {
                captured.append("CALLED");
                return "{}";
            }
        };

        assertThatThrownBy(() ->
            gateway.generate(new PromptRequest("文本", List.of("小明"), List.of()))
        ).isInstanceOf(AnonymizationException.class);
        // 硬阻断:send 从未被调用,没有任何出网
        assertThat(captured.toString()).isEmpty();
    }

    @Test
    void 智能层异常包装为网关异常() {
        SmartLayerAiGateway gateway = new SmartLayerAiGateway(anonymizer, "http://unused", 1) {
            @Override
            protected String send(String path, String jsonBody) {
                throw new RuntimeException("connection refused");
            }
        };

        assertThatThrownBy(() ->
            gateway.generate(new PromptRequest("文本", List.of(), List.of()))
        ).isInstanceOf(AiGatewayException.class);
    }

    @Test
    void result字段兼容content缺失() {
        SmartLayerAiGateway gateway = gatewayWith(new StringBuilder(),
            "{\"agent\":\"assessment\",\"result\":\"占位草案\"}");

        String result = gateway.generate(new PromptRequest("文本", List.of(), List.of()));

        assertThat(result).isEqualTo("占位草案");
    }
}
