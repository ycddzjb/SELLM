package com.sellm.teaching.dto;

/** VR 终端回传训练数据。observation 明文传入,由服务端加密落库。 */
public class VrSessionRequest {
    private Long prescriptionId;
    private int durationSec;
    private String completion;      // JSON:完成度/正确率
    private boolean discomfortFlag; // 不适熔断触发
    private String observation;     // 情绪/行为观测(PII)
    private String rawData;         // JSON 原始回传

    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public int getDurationSec() { return durationSec; }
    public void setDurationSec(int durationSec) { this.durationSec = durationSec; }
    public String getCompletion() { return completion; }
    public void setCompletion(String completion) { this.completion = completion; }
    public boolean isDiscomfortFlag() { return discomfortFlag; }
    public void setDiscomfortFlag(boolean discomfortFlag) { this.discomfortFlag = discomfortFlag; }
    public String getObservation() { return observation; }
    public void setObservation(String observation) { this.observation = observation; }
    public String getRawData() { return rawData; }
    public void setRawData(String rawData) { this.rawData = rawData; }
}
