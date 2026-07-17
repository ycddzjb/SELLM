package com.sellm.child;

import com.sellm.child.dto.ChildRequest;
import com.sellm.child.dto.ChildResponse;
import com.sellm.child.dto.ChildAnonProfileResponse;
import com.sellm.anonymizer.Anonymizer;
import com.sellm.common.BusinessException;
import com.sellm.common.AssessmentPurpose;
import com.sellm.common.ErrorCode;
import com.sellm.common.Result;
import com.sellm.scale.Scale;
import com.sellm.scale.ScaleRepository;
import com.sellm.scale.dto.ScaleResponse;
import com.sellm.security.AccessGuard;
import com.sellm.security.AuthPrincipal;
import com.sellm.security.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/children")
public class ChildController {

    private final ChildRepository repository;
    private final CurrentUser currentUser;
    private final AccessGuard accessGuard;
    private final ScaleRepository scaleRepository;
    private final Anonymizer anonymizer;

    public ChildController(ChildRepository repository, CurrentUser currentUser, AccessGuard accessGuard,
                           ScaleRepository scaleRepository, Anonymizer anonymizer) {
        this.repository = repository;
        this.currentUser = currentUser;
        this.accessGuard = accessGuard;
        this.scaleRepository = scaleRepository;
        this.anonymizer = anonymizer;
    }

    @PostMapping
    public Result<Long> create(@RequestBody ChildRequest req) {
        AuthPrincipal me = currentUser.require();
        // 建档归属:orgId 以创建者所属机构为准(老师/管理者),忽略请求里的 orgId 越权设定
        Long orgId = me.getOrgId();
        Child child = new Child(null, req.getName(), req.getDisorderType(),
            orgId, req.getGuardianUserId());
        applyExtended(child, req);
        Child saved = repository.save(child);
        return Result.ok(saved.getId());
    }

    @GetMapping("/{id}")
    public Result<ChildResponse> get(@PathVariable Long id) {
        AuthPrincipal me = currentUser.require();
        Child c = repository.findById(id);
        if (c == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        accessGuard.checkChildAccess(me, c);   // 越权 → 403
        return Result.ok(toResponse(c));
    }

    /**
     * 按儿童障碍类型推荐适配量表(老师仍可手选全部)。行级权限。
     * 可选 ?purpose= 按评估目的(筛查/诊断/功能评估/疗效)进一步筛选:量表 purpose CSV 含该目的即命中。
     * 注:年龄维匹配待 Child 引入月龄/出生日期字段后补充(见推荐算法 TODO)。
     */
    @GetMapping("/{id}/recommended-scales")
    public Result<List<ScaleResponse>> recommendedScales(@PathVariable Long id,
                                                         @RequestParam(required = false) String purpose) {
        AuthPrincipal me = currentUser.require();
        Child c = repository.findById(id);
        if (c == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        accessGuard.checkChildAccess(me, c);
        String wantPurpose = (purpose == null || purpose.isBlank()) ? null : purpose.trim();
        AssessmentPurpose.validateCsv(wantPurpose); // 非法目的码 → 400
        List<ScaleResponse> out = new ArrayList<>();
        String type = c.getDisorderType();
        if (type != null && !type.isBlank()) {
            // 残障类型可多选(逗号/顿号拼接):逐类型取推荐量表并集,按 scaleId 去重
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String t : type.split("[,，、]")) {
                String one = t.trim();
                if (one.isEmpty()) continue;
                for (Scale s : scaleRepository.listByDisorderType(one)) {
                    if (wantPurpose != null && !AssessmentPurpose.fromCsv(s.getPurpose())
                            .contains(AssessmentPurpose.valueOf(wantPurpose))) {
                        continue; // 目的不匹配则跳过
                    }
                    // TODO(年龄维): Child 引入月龄后,按 [ageMinMonths, ageMaxMonths] 与儿童月龄取交集过滤。
                    if (seen.add(s.getScaleId())) out.add(ScaleResponse.of(s, false));
                }
            }
        }
        return Result.ok(out);
    }

    /**
     * 儿童脱敏画像 —— 跨服务取上下文的唯一合法出参(供 teaching/aids 等 Agent)。
     * 行级权限同 get;出参经 Anonymizer 擦洗,不含明文姓名/电话/证件,自由文本残留 PII 时硬阻断。
     */
    @GetMapping("/{id}/profile-anon")
    public Result<ChildAnonProfileResponse> profileAnon(@PathVariable Long id) {
        AuthPrincipal me = currentUser.require();
        Child c = repository.findById(id);
        if (c == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        accessGuard.checkChildAccess(me, c);   // 越权 → 403
        return Result.ok(toAnonProfile(c));
    }

    @GetMapping
    public Result<List<ChildResponse>> list() {
        AuthPrincipal me = currentUser.require();
        List<ChildResponse> out = new ArrayList<>();
        for (Child c : repository.findAll()) {
            if (accessGuard.canAccess(me, c)) {   // 行级过滤:只返回有权的
                out.add(toResponse(c));
            }
        }
        return Result.ok(out);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ChildRequest req) {
        AuthPrincipal me = currentUser.require();
        Child existing = repository.findById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        accessGuard.checkChildAccess(me, existing);
        // 保持归属不变(orgId/guardian 沿用现有),只改可编辑字段
        Child updated = new Child(id, req.getName(), req.getDisorderType(),
            existing.getOrgId(), existing.getGuardianUserId());
        applyExtended(updated, req);
        // lastAssessmentBaseline 由评估流程写入,不在建档表单;更新时保留现有值
        updated.setLastAssessmentBaseline(existing.getLastAssessmentBaseline());
        repository.update(updated);
        return Result.ok(null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        AuthPrincipal me = currentUser.require();
        Child existing = repository.findById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        accessGuard.checkChildAccess(me, existing);
        repository.deleteById(id);
        return Result.ok(null);
    }

    private ChildResponse toResponse(Child c) {
        return ChildResponse.of(c);
    }

    /**
     * 装配脱敏画像:用本档案姓名作脱敏词擦洗各自由文本字段(同时擦电话/证件/邮箱正则)。
     * 任一字段脱敏校验未通过(残留 PII)→ AnonymizationException 上抛,硬阻断不出网。
     */
    private ChildAnonProfileResponse toAnonProfile(Child c) {
        String name = c.getName();
        List<String> names = (name == null || name.isBlank()) ? List.of() : List.of(name);
        return new ChildAnonProfileResponse(
            "[儿童" + c.getId() + "]",
            c.getDisorderType(),
            scrub(c.getBaselineSummary(), names),
            scrub(c.getAnnualIepSummary(), names),
            scrub(c.getMonthlyGoal(), names),
            scrub(c.getInterventionProgress(), names));
    }

    /** 对单个自由文本字段脱敏(空值直接返回);残留 PII 抛 AnonymizationException 硬阻断。 */
    private String scrub(String text, List<String> names) {
        if (text == null || text.isBlank()) {
            return text;
        }
        return anonymizer.anonymize(text, names, List.of()).getAnonymizedText();
    }

    /** 把请求里的扩展字段装配到 Child(create/update 复用)。 */
    private void applyExtended(Child child, ChildRequest req) {
        child.setBaselineSummary(req.getBaselineSummary());
        child.setAnnualIepSummary(req.getAnnualIepSummary());
        child.setQuarterlyGoal(req.getQuarterlyGoal());
        child.setMonthlyGoal(req.getMonthlyGoal());
        child.setReassessDate(req.getReassessDate());
        child.setIepDueDate(req.getIepDueDate());
        child.setInterventionProgress(req.getInterventionProgress());
        child.setDisorderLevel(req.getDisorderLevel());
    }
}
