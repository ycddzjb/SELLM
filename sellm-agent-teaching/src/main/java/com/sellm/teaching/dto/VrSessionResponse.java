package com.sellm.teaching.dto;

import com.sellm.teaching.VrSessionRecord;

public class VrSessionResponse {
    private Long id;
    private Long prescriptionId;
    private int durationSec;
    private String completion;
    private boolean discomfortFlag;
    private String observation;   // 已解密明文
    private String rawData;

    public static VrSessionResponse of(VrSessionRecord s) {
        VrSessionResponse r = new VrSessionResponse();
        r.id = s.getId();
        r.prescriptionId = s.getPrescriptionId();
        r.durationSec = s.getDurationSec();
        r.completion = s.getCompletion();
        r.discomfortFlag = s.isDiscomfortFlag();
        r.observation = s.getObservation();
        r.rawData = s.getRawData();
        return r;
    }

    public Long getId() { return id; }
    public Long getPrescriptionId() { return prescriptionId; }
    public int getDurationSec() { return durationSec; }
    public String getCompletion() { return completion; }
    public boolean isDiscomfortFlag() { return discomfortFlag; }
    public String getObservation() { return observation; }
    public String getRawData() { return rawData; }
}
