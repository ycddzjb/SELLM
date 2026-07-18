package com.sellm.teaching;

import com.sellm.common.crypto.FieldCipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 教学 Agent 只依赖 sellm-common-core(有 FieldCipher 接口),不依赖 common-backend 的 AesFieldCipher。
 * 这里自带一份 AES-256-GCM 实现,供 VR 训练记录 observation 字段加密落库。
 * aes-key 由 sellm.crypto.aes-key 注入(dev/test 有默认 32 字节 key,生产必须覆盖)。
 */
@Configuration
public class VrCryptoConfig {

    @Bean
    public FieldCipher fieldCipher(@Value("${sellm.crypto.aes-key:}") String aesKey) {
        return new GcmFieldCipher(aesKey);
    }

    static class GcmFieldCipher implements FieldCipher {
        private static final int IV_LEN = 12;
        private static final int TAG_BITS = 128;
        private static final String TRANSFORM = "AES/GCM/NoPadding";
        private final SecretKeySpec keySpec;
        private final SecureRandom random = new SecureRandom();

        GcmFieldCipher(String aesKey) {
            if (aesKey == null || aesKey.getBytes(StandardCharsets.UTF_8).length != 32) {
                throw new IllegalArgumentException("sellm.crypto.aes-key 必须是 32 字节(AES-256)");
            }
            this.keySpec = new SecretKeySpec(aesKey.getBytes(StandardCharsets.UTF_8), "AES");
        }

        @Override
        public String encrypt(String plaintext) {
            try {
                byte[] iv = new byte[IV_LEN];
                random.nextBytes(iv);
                Cipher c = Cipher.getInstance(TRANSFORM);
                c.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
                byte[] ct = c.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
                byte[] out = new byte[iv.length + ct.length];
                System.arraycopy(iv, 0, out, 0, iv.length);
                System.arraycopy(ct, 0, out, iv.length, ct.length);
                return Base64.getEncoder().encodeToString(out);
            } catch (Exception e) {
                throw new IllegalStateException("加密失败", e);
            }
        }

        @Override
        public String decrypt(String ciphertext) {
            byte[] all = Base64.getDecoder().decode(ciphertext);
            if (all.length < IV_LEN) throw new IllegalArgumentException("密文长度非法");
            try {
                byte[] iv = new byte[IV_LEN];
                byte[] ct = new byte[all.length - IV_LEN];
                System.arraycopy(all, 0, iv, 0, IV_LEN);
                System.arraycopy(all, IV_LEN, ct, 0, ct.length);
                Cipher c = Cipher.getInstance(TRANSFORM);
                c.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
                return new String(c.doFinal(ct), StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new IllegalStateException("解密失败", e);
            }
        }
    }
}
