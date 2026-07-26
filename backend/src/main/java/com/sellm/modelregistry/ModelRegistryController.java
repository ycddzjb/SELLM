package com.sellm.modelregistry;

import com.sellm.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 模型注册表后台管理(超管)+ 内网拉取端点。
 *
 * <p>端点级 RBAC 在 SecurityConfig:{@code /api/admin/models/**} 限 SUPER_ADMIN;
 * {@code /internal/models} 供 smart-layer 内网拉取(部署侧只对内网开放)。
 * 注册表只存 api_key_ref 别名,响应不含明文 key,守密钥红线。
 */
@RestController
public class ModelRegistryController {

    private final ModelRegistryRepository repository;
    private final ModelRegistryChangePublisher changePublisher;
    private final ModelUsageRepository usageRepository;

    public ModelRegistryController(ModelRegistryRepository repository,
                                   ModelRegistryChangePublisher changePublisher,
                                   ModelUsageRepository usageRepository) {
        this.repository = repository;
        this.changePublisher = changePublisher;
        this.usageRepository = usageRepository;
    }

    // ── 后台管理(超管)──
    @GetMapping("/api/admin/models")
    public Result<List<ModelRegistryEntry>> list() {
        return Result.ok(repository.findAll());
    }

    @PostMapping("/api/admin/models")
    public Result<Long> create(@RequestBody ModelRegistryEntry req) {
        req.setId(null);
        if (req.getEnabled() == null) req.setEnabled(Boolean.FALSE);
        if (req.getPriority() == null) req.setPriority(100);
        ModelRegistryEntry saved = repository.save(req);
        changePublisher.publishChanged();
        return Result.ok(saved.getId());
    }

    @PutMapping("/api/admin/models/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ModelRegistryEntry req) {
        req.setId(id);
        repository.update(req);
        changePublisher.publishChanged();
        return Result.ok(null);
    }

    @PutMapping("/api/admin/models/{id}/enabled")
    public Result<Void> setEnabled(@PathVariable Long id, @RequestParam boolean value) {
        repository.setEnabled(id, value);
        changePublisher.publishChanged();
        return Result.ok(null);
    }

    @DeleteMapping("/api/admin/models/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        repository.deleteById(id);
        changePublisher.publishChanged();
        return Result.ok(null);
    }

    // ── 内网拉取(供 smart-layer)──
    /** 只返回 enabled 模型供路由层缓存。不含明文 key(仅 api_key_ref 别名)。 */
    @GetMapping("/internal/models")
    public Result<List<ModelRegistryEntry>> internalEnabled() {
        return Result.ok(repository.findEnabled());
    }

    /** smart-layer 调用模型后上报统计(内网)。fire-and-forget,累加调用量/成功/延迟。 */
    @PostMapping("/internal/models/{id}/usage")
    public Result<Void> reportUsage(@PathVariable Long id, @RequestBody UsageReport report) {
        usageRepository.record(id, report.isSuccess(), report.getLatencyMs());
        return Result.ok(null);
    }

    /** 后台查模型调用统计(超管):calls/successes/successRate/avgLatencyMs/lastUsedAt。 */
    @GetMapping("/api/admin/models/{id}/usage")
    public Result<java.util.Map<String, Object>> usage(@PathVariable Long id) {
        return Result.ok(usageRepository.findById(id));
    }

    public static class UsageReport {
        private boolean success;
        private long latencyMs;
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public long getLatencyMs() { return latencyMs; }
        public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }
    }
}
