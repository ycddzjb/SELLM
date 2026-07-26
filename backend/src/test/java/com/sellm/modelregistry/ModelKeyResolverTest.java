package com.sellm.modelregistry;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class ModelKeyResolverTest {

    @Test
    void 别名解析到对应env的真实key() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("SELLM_MODELKEY_QWEN", "sk-real-qwen-key");
        ModelKeyResolver resolver = new ModelKeyResolver(env);

        assertThat(resolver.resolve("QWEN")).isEqualTo("sk-real-qwen-key");
        assertThat(resolver.resolve("qwen")).isEqualTo("sk-real-qwen-key");  // 大小写归一
        assertThat(resolver.hasKey("QWEN")).isTrue();
    }

    @Test
    void 别名空或env未配返回null不报错() {
        MockEnvironment env = new MockEnvironment();
        ModelKeyResolver resolver = new ModelKeyResolver(env);

        assertThat(resolver.resolve(null)).isNull();
        assertThat(resolver.resolve("")).isNull();
        assertThat(resolver.resolve("MISSING")).isNull();
        assertThat(resolver.hasKey("MISSING")).isFalse();
    }
}
