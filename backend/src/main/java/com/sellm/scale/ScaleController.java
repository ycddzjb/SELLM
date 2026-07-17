package com.sellm.scale;

import com.sellm.common.BusinessException;
import com.sellm.common.ErrorCode;
import com.sellm.common.Result;
import com.sellm.scale.dto.GenerateItemsRequest;
import com.sellm.scale.dto.GeneratedItemsResult;
import com.sellm.scale.dto.ScaleItemDto;
import com.sellm.scale.dto.ScaleRequest;
import com.sellm.scale.dto.ScaleResponse;
import com.sellm.scale.dto.ScoreBandDto;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 量表库管理:超管维护(写),已登录用户可读(评估时老师动态取量表定义)。
 * 端点级授权在 SecurityConfig:写仅 SUPER_ADMIN,读 authenticated。
 */
@RestController
@RequestMapping("/api/scales")
public class ScaleController {

    private final ScaleRepository repository;
    private final ScaleItemGenService itemGenService;

    public ScaleController(ScaleRepository repository, ScaleItemGenService itemGenService) {
        this.repository = repository;
        this.itemGenService = itemGenService;
    }

    /** 列表(可选 ?disorderType= 过滤),仅头信息。 */
    @GetMapping
    public Result<List<ScaleResponse>> list(@RequestParam(required = false) String disorderType) {
        List<Scale> scales = (disorderType == null || disorderType.isBlank())
            ? repository.listAll()
            : repository.listByDisorderType(disorderType);
        List<ScaleResponse> out = new ArrayList<>();
        for (Scale s : scales) {
            out.add(ScaleResponse.of(s, false));
        }
        return Result.ok(out);
    }

    /** 详情(含题目 + 分段)。 */
    @GetMapping("/{scaleId}")
    public Result<ScaleResponse> detail(@PathVariable String scaleId) {
        Scale scale = repository.findById(scaleId);
        if (scale == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        return Result.ok(ScaleResponse.of(scale, true));
    }

    /**
     * AI 生成可打分题目草案 + 默认分段(超管)。据量表元数据生成 count 道题目,**不落库**,
     * 返回题目+分段草案供前端预览/编辑后走 PUT /api/scales/{scaleId} 保存(题目+分段一起落库,即可现场答题计分)。
     * AI 只产草案,人工定稿。
     */
    @PostMapping("/{scaleId}/generate-items")
    public Result<GeneratedItemsResult> generateItems(@PathVariable String scaleId,
                                                       @RequestBody GenerateItemsRequest req) {
        Scale scale = repository.findById(scaleId);
        if (scale == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        return Result.ok(itemGenService.generateItemsWithBands(scale, req.getCount(), req.getDimensions()));
    }

    /**
     * 追加一个新批次题目(超管定稿落库):把编辑好的题目+分段作为新批次追加,不删旧批。
     * 返回新批次号。itemId/batch 由后端统一分配(b{batch}_qN)。
     */
    @PostMapping("/{scaleId}/batches")
    public Result<Integer> appendBatch(@PathVariable String scaleId, @RequestBody ScaleRequest req) {
        if (repository.findById(scaleId) == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        List<ScaleItem> items = new ArrayList<>();
        if (req.getItems() != null) {
            for (ScaleItemDto d : req.getItems()) {
                items.add(new ScaleItem(d.getItemId(), d.getStem(), d.getDimension(), d.getSortOrder(), d.getMaxScore()));
            }
        }
        if (items.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "批次题目不能为空");
        }
        List<ScoreBand> bands = new ArrayList<>();
        if (req.getBands() != null) {
            for (ScoreBandDto d : req.getBands()) {
                bands.add(new ScoreBand(d.getLowerBound(), d.getUpperBound(), d.getLabel(), d.getInterpretation()));
            }
        }
        int batch = repository.appendBatch(scaleId, items, bands);
        return Result.ok(batch);
    }

    /** 列出该量表已有的批次号(升序)。 */
    @GetMapping("/{scaleId}/batches")
    public Result<List<Integer>> listBatches(@PathVariable String scaleId) {
        if (repository.findById(scaleId) == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        return Result.ok(repository.listBatches(scaleId));
    }

    /** 创建(超管)。 */
    @PostMapping
    public Result<String> create(@RequestBody ScaleRequest req) {
        if (req.getScaleId() == null || req.getScaleId().isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "请填写量表ID");
        }
        if (repository.findById(req.getScaleId()) != null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表ID已存在");
        }
        repository.save(toScale(req.getScaleId(), req));
        return Result.ok(req.getScaleId());
    }

    /** 更新(超管):以路径 scaleId 为准。 */
    @PutMapping("/{scaleId}")
    public Result<Void> update(@PathVariable String scaleId, @RequestBody ScaleRequest req) {
        if (repository.findById(scaleId) == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        repository.update(toScale(scaleId, req));
        return Result.ok(null);
    }

    /** 删除(超管)。 */
    @DeleteMapping("/{scaleId}")
    public Result<Void> delete(@PathVariable String scaleId) {
        if (repository.findById(scaleId) == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "量表不存在");
        }
        repository.deleteById(scaleId);
        return Result.ok(null);
    }

    private Scale toScale(String scaleId, ScaleRequest req) {
        List<ScaleItem> items = new ArrayList<>();
        if (req.getItems() != null) {
            for (ScaleItemDto d : req.getItems()) {
                items.add(new ScaleItem(d.getItemId(), d.getStem(), d.getDimension(),
                    d.getSortOrder(), d.getMaxScore()));
            }
        }
        ScoringRule rule = null;
        if (req.getBands() != null && !req.getBands().isEmpty()) {
            List<ScoreBand> bands = new ArrayList<>();
            for (ScoreBandDto d : req.getBands()) {
                bands.add(new ScoreBand(d.getLowerBound(), d.getUpperBound(),
                    d.getLabel(), d.getInterpretation()));
            }
            rule = new ScoringRule(bands);
        }
        return new Scale(scaleId, req.getName(), req.getVersion(),
            req.getDisorderType(), req.getDescription(),
            req.getPurpose(), req.getAgeMinMonths(), req.getAgeMaxMonths(),
            req.getAdminCost(), req.getHasLocalNorm(), req.getPsychometricNotes(),
            items, rule);
    }
}
