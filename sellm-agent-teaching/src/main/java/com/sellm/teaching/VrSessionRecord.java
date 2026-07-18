package com.sellm.teaching;

import java.time.LocalDateTime;

public class VrSessionRecord {
    private Long id;
    private Long prescriptionId;
    private int durationSec;
    private String completion;
    private boolean discomfortFlag;
    private String observation;   // 明文进出;落库前由 AppService 加密,读出后解密
    private String rawData;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
