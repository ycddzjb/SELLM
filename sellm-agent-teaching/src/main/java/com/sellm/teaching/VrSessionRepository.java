package com.sellm.teaching;

import com.sellm.common.crypto.FieldCipher;
import org.springframework.stereotype.Repository;

import java.util.List;

/** VR 训练记录仓储。observation 为 PII,落库前加密、读出后解密。 */
@Repository
public class VrSessionRepository {
    private final VrSessionMapper mapper;
    private final FieldCipher cipher;

    public VrSessionRepository(VrSessionMapper mapper, FieldCipher cipher) {
        this.mapper = mapper;
        this.cipher = cipher;
    }

    public VrSessionRecord save(VrSessionRecord s) {
        String plain = s.getObservation();
        if (plain != null && !plain.isEmpty()) {
            s.setObservation(cipher.encrypt(plain));
        }
        mapper.insert(s);
        s.setObservation(plain);   // 回填明文供调用方使用
        return s;
    }

    public List<VrSessionRecord> listByPrescription(Long prescriptionId) {
        List<VrSessionRecord> list = mapper.listByPrescription(prescriptionId);
        for (VrSessionRecord s : list) {
            String enc = s.getObservation();
            if (enc != null && !enc.isEmpty()) {
                try {
                    s.setObservation(cipher.decrypt(enc));
                } catch (RuntimeException e) {
                    s.setObservation("");   // 解密失败不泄露密文
                }
            }
        }
        return list;
    }
}
