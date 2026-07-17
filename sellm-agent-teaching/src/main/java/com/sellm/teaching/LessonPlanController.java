package com.sellm.teaching;

import com.sellm.agentcommon.UnauthorizedException;
import com.sellm.common.Result;
import com.sellm.teaching.dto.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teaching/lesson-plans")
public class LessonPlanController {

    private final TeachingAppService appService;
    public LessonPlanController(TeachingAppService appService) { this.appService = appService; }

    @PostMapping
    public Result<PlanResponse> generate(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                         @RequestBody GeneratePlanRequest req) {
        requireUser(userId);
        return Result.ok(appService.generatePlan(userId, req));
    }

    /** 功能2:上传教师初稿 → 大模型优化 → 落 DRAFT。 */
    @PostMapping("/optimize")
    public Result<PlanResponse> optimize(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                         @RequestBody GeneratePlanRequest req) {
        requireUser(userId);
        return Result.ok(appService.optimizePlan(userId, req));
    }

    @PutMapping("/{id}")
    public Result<PlanResponse> edit(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                     @PathVariable("id") Long id, @RequestBody EditRequest req) {
        requireUser(userId);
        return Result.ok(appService.editPlan(userId, id, req));
    }

    @PostMapping("/{id}/finalize")
    public Result<PlanResponse> finalizePlan(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                             @PathVariable("id") Long id) {
        requireUser(userId);
        return Result.ok(appService.finalizePlan(userId, id));
    }

    @GetMapping("/{id}")
    public Result<PlanResponse> get(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                    @PathVariable("id") Long id) {
        requireUser(userId);
        return Result.ok(appService.getPlan(userId, id));
    }

    @GetMapping
    public Result<List<PlanResponse>> list(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        return Result.ok(appService.listPlans(userId));
    }

    /** 超管:全平台教案列表(非超管 403)。/all 与 /{id} 路径区分。 */
    @GetMapping("/all")
    public Result<List<PlanResponse>> listAll(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                              @RequestHeader(value = "X-User-Role", required = false) String role) {
        requireUser(userId);
        requireSuperAdmin(role);
        return Result.ok(appService.listAllPlans());
    }

    /** 删除:超管(X-User-Role=SUPER_ADMIN)→全平台硬删;其他角色→软删自己的(行级)。 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                               @RequestHeader(value = "X-User-Role", required = false) String role,
                               @PathVariable("id") Long id) {
        requireUser(userId);
        if ("SUPER_ADMIN".equals(role)) {
            appService.hardDeletePlan(id);
        } else {
            appService.deletePlan(userId, id);
        }
        return Result.ok(null);
    }

    private void requireUser(Long userId) {
        if (userId == null) throw new UnauthorizedException("缺少 X-User-Id");
    }

    private void requireSuperAdmin(String role) {
        if (!"SUPER_ADMIN".equals(role))
            throw new com.sellm.common.BusinessException(com.sellm.common.ErrorCode.ACCESS_DENIED, "仅超级管理员可访问");
    }
}
