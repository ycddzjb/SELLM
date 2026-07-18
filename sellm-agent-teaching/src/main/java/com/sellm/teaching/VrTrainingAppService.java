package com.sellm.teaching;

import com.sellm.teaching.dto.GenerateVrPrescriptionRequest;
import com.sellm.teaching.dto.VrPrescriptionResponse;
import com.sellm.teaching.dto.VrSessionRequest;
import com.sellm.teaching.dto.VrSessionResponse;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * VR 交互训练:处方编排 + 数据闭环。
 * 三红线:① 生成经 smart-layer,入参脱敏(不还原);② AI 产物 status=DRAFT,定稿才落库;
 * ③ 训练记录 observation 由 VrSessionRepository 加密落库。
 */
@Service
public class VrTrainingAppService {

    private final VrPrescriptionRepository prescriptionRepo;
    private final VrSessionRepository sessionRepo;
    private final SmartLayerClient smartLayer;

    public VrTrainingAppService(VrPrescriptionRepository prescriptionRepo,
                                VrSessionRepository sessionRepo,
                                SmartLayerClient smartLayer) {
        this.prescriptionRepo = prescriptionRepo;
        this.sessionRepo = sessionRepo;
        this.smartLayer = smartLayer;
    }

    /** 生成处方草案:走 smart-layer,返回 DRAFT,不落库(教师定稿才入库)。 */
    public VrPrescriptionResponse generateDraft(Long userId, GenerateVrPrescriptionRequest req) {
        String draft = smartLayer.generateVrPrescription(
                req.getDisorderType(), req.getTrainGoal(), req.getSceneId(), req.getAnonProfile());
        VrPrescription p = new VrPrescription();
        p.setChildId(req.getChildId());
        p.setDisorderType(req.getDisorderType());
        p.setTrainGoal(req.getTrainGoal());
        p.setSceneId(req.getSceneId());
        p.setAiDraft(draft);
        p.setStatus("DRAFT");
        p.setCreatedBy(userId);
        return VrPrescriptionResponse.of(p);   // 不落库
    }

    /** 定稿保存(教师编辑后)。id 为空则新建,否则更新(行级校验)。 */
    public VrPrescriptionResponse save(Long userId, VrPrescription p) {
        if (p.getId() != null) {
            VrPrescription exist = prescriptionRepo.findById(p.getId());
            if (exist == null || !userId.equals(exist.getCreatedBy())) {
                throw new com.sellm.common.BusinessException(
                        com.sellm.common.ErrorCode.ACCESS_DENIED, "无权修改该处方");
            }
        }
        p.setCreatedBy(userId);
        if (p.getStatus() == null || p.getStatus().isEmpty()) p.setStatus("FINAL");
        return VrPrescriptionResponse.of(prescriptionRepo.save(p));
    }

    public List<VrPrescriptionResponse> list(Long userId, Long childId) {
        return prescriptionRepo.listByOwnerAndChild(userId, childId).stream()
                .map(VrPrescriptionResponse::of).collect(Collectors.toList());
    }

    public int softDelete(Long userId, Long id) {
        return prescriptionRepo.softDelete(id, userId);
    }

    /** VR 终端回传训练数据。observation 加密落库(仓储内处理)。 */
    public VrSessionResponse recordSession(VrSessionRequest req) {
        VrSessionRecord s = new VrSessionRecord();
        s.setPrescriptionId(req.getPrescriptionId());
        s.setDurationSec(req.getDurationSec());
        s.setCompletion(req.getCompletion());
        s.setDiscomfortFlag(req.isDiscomfortFlag());
        s.setObservation(req.getObservation());
        s.setRawData(req.getRawData());
        return VrSessionResponse.of(sessionRepo.save(s));
    }

    public List<VrSessionResponse> listSessions(Long prescriptionId) {
        return sessionRepo.listByPrescription(prescriptionId).stream()
                .map(VrSessionResponse::of).collect(Collectors.toList());
    }

    /**
     * AI 解读训练记录出康复建议草案(一期简版:汇总完成度+不适标记,标"草案")。
     * 二期接 smart-layer 增强。
     */
    public String analyzeSession(Long sessionId, Long prescriptionId) {
        List<VrSessionRecord> sessions = sessionRepo.listByPrescription(prescriptionId);
        VrSessionRecord target = sessions.stream()
                .filter(s -> s.getId() != null && s.getId().equals(sessionId))
                .findFirst().orElse(null);
        if (target == null) return "【草案】未找到该训练记录";
        StringBuilder sb = new StringBuilder("【康复建议草案(需康复师定稿)】\n");
        sb.append("训练时长:").append(target.getDurationSec()).append(" 秒\n");
        sb.append("任务表现:").append(target.getCompletion() == null ? "无" : target.getCompletion()).append("\n");
        if (target.isDiscomfortFlag()) {
            sb.append("⚠ 本次出现不适熔断,建议下次降低运动强度/亮度/音量,缩短单次时长。\n");
        } else {
            sb.append("本次未见不适,可按处方计划推进;若正确率稳定可适度提升场景难度。\n");
        }
        return sb.toString();
    }
}
