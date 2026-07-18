package com.sellm.teaching;

import com.sellm.agentcommon.UnauthorizedException;
import com.sellm.common.Result;
import com.sellm.teaching.dto.GenerateVrPrescriptionRequest;
import com.sellm.teaching.dto.VrPrescriptionResponse;
import com.sellm.teaching.dto.VrSessionRequest;
import com.sellm.teaching.dto.VrSessionResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** VR 交互训练:处方 CRUD + 训练数据回传/看板/解读。X-User-Id 鉴权 + createdBy 行级。 */
@RestController
@RequestMapping("/api/teaching/vr")
public class VrTrainingController {

    private final VrTrainingAppService appService;
    public VrTrainingController(VrTrainingAppService appService) { this.appService = appService; }

    /** 生成处方草案(不落库)。 */
    @PostMapping("/prescriptions/generate")
    public Result<VrPrescriptionResponse> generate(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                   @RequestBody GenerateVrPrescriptionRequest req) {
        requireUser(userId);
        return Result.ok(appService.generateDraft(userId, req));
    }

    /** 定稿保存处方。 */
    @PostMapping("/prescriptions")
    public Result<VrPrescriptionResponse> save(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                               @RequestBody VrPrescription p) {
        requireUser(userId);
        return Result.ok(appService.save(userId, p));
    }

    /** 列处方(行级仅本人)。 */
    @GetMapping("/prescriptions")
    public Result<List<VrPrescriptionResponse>> list(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                     @RequestParam(name = "childId", required = false) Long childId) {
        requireUser(userId);
        return Result.ok(appService.list(userId, childId));
    }

    /** 软删处方。 */
    @DeleteMapping("/prescriptions/{id}")
    public Result<Integer> delete(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                  @PathVariable("id") Long id) {
        requireUser(userId);
        return Result.ok(appService.softDelete(userId, id));
    }

    /** VR 终端回传训练数据。 */
    @PostMapping("/sessions")
    public Result<VrSessionResponse> recordSession(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                   @RequestBody VrSessionRequest req) {
        requireUser(userId);
        return Result.ok(appService.recordSession(req));
    }

    /** 训练记录看板。 */
    @GetMapping("/sessions")
    public Result<List<VrSessionResponse>> listSessions(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                        @RequestParam(name = "prescriptionId") Long prescriptionId) {
        requireUser(userId);
        return Result.ok(appService.listSessions(prescriptionId));
    }

    /** AI 解读出康复建议草案。 */
    @PostMapping("/sessions/{id}/analyze")
    public Result<String> analyze(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                  @PathVariable("id") Long id,
                                  @RequestParam(name = "prescriptionId") Long prescriptionId) {
        requireUser(userId);
        return Result.ok(appService.analyzeSession(id, prescriptionId));
    }

    private void requireUser(Long userId) {
        if (userId == null) throw new UnauthorizedException("缺少 X-User-Id");
    }
}
