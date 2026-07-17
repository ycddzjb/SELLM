package com.sellm.scale;

import com.sellm.common.AssessmentPurpose;
import com.sellm.common.DisorderType;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ScaleRepository {

    private final ScaleMapper mapper;

    public ScaleRepository(ScaleMapper mapper) {
        this.mapper = mapper;
    }

    public Scale findById(String scaleId) {
        Map<String, Object> head = mapper.findScaleById(scaleId);
        if (head == null) {
            return null;
        }
        List<ScaleItem> items = toItems(mapper.findItems(scaleId));
        List<ScoreBand> bands = toBands(mapper.findBands(scaleId));
        ScoringRule rule = bands.isEmpty() ? null : new ScoringRule(bands);
        return buildScale(head, items, rule);
    }

    /** 取单批 Scale 子集(只含该批 items + 该批 band),供按批施测/计分。批次不存在则 items/rule 为空。 */
    public Scale findByBatch(String scaleId, int batch) {
        Map<String, Object> head = mapper.findScaleById(scaleId);
        if (head == null) {
            return null;
        }
        List<ScaleItem> items = toItems(mapper.findItemsByBatch(scaleId, batch));
        List<ScoreBand> bands = toBands(mapper.findBandsByBatch(scaleId, batch));
        ScoringRule rule = bands.isEmpty() ? null : new ScoringRule(bands);
        return buildScale(head, items, rule);
    }

    /** 该量表已有的批次号列表(升序)。 */
    public List<Integer> listBatches(String scaleId) {
        return mapper.findDistinctBatches(scaleId);
    }

    private List<ScaleItem> toItems(List<Map<String, Object>> rows) {
        List<ScaleItem> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            items.add(new ScaleItem(
                (String) row.get("itemId"),
                (String) row.get("stem"),
                (String) row.get("dimension"),
                row.get("sortOrder") == null ? 0 : ((Number) row.get("sortOrder")).intValue(),
                row.get("maxScore") == null ? 4 : ((Number) row.get("maxScore")).doubleValue(),
                row.get("batch") == null ? 1 : ((Number) row.get("batch")).intValue()));
        }
        return items;
    }

    private List<ScoreBand> toBands(List<Map<String, Object>> rows) {
        List<ScoreBand> bands = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            bands.add(new ScoreBand(
                ((Number) row.get("lowerBound")).doubleValue(),
                ((Number) row.get("upperBound")).doubleValue(),
                (String) row.get("label"),
                (String) row.get("interpretation"),
                row.get("batch") == null ? 1 : ((Number) row.get("batch")).intValue()));
        }
        return bands;
    }

    /** 由头行 map + items/rule 组装 Scale,统一新增列的读取与类型转换。 */
    private Scale buildScale(Map<String, Object> head, List<ScaleItem> items, ScoringRule rule) {
        return new Scale(
            (String) head.get("scaleId"),
            (String) head.get("name"),
            (String) head.get("version"),
            (String) head.get("disorderType"),
            (String) head.get("description"),
            (String) head.get("purpose"),
            head.get("ageMinMonths") == null ? null : ((Number) head.get("ageMinMonths")).intValue(),
            head.get("ageMaxMonths") == null ? null : ((Number) head.get("ageMaxMonths")).intValue(),
            (String) head.get("adminCost"),
            (Boolean) head.get("hasLocalNorm"),
            (String) head.get("psychometricNotes"),
            items, rule);
    }

    /** 列表用:仅头信息(不含 items/bands)。 */
    public List<Scale> listAll() {
        return toHeadList(mapper.findAllScales());
    }

    /** 按品类筛选,仅头信息。 */
    public List<Scale> listByDisorderType(String disorderType) {
        return toHeadList(mapper.findScalesByDisorderType(disorderType));
    }

    @Transactional
    public void save(Scale scale) {
        mapper.insertScale(toHeadMap(scale));
        insertItemsAndBands(scale);
    }

    @Transactional
    public void update(Scale scale) {
        mapper.updateScale(toHeadMap(scale));
        // 整体替换 items/bands
        mapper.deleteItemsByScale(scale.getScaleId());
        mapper.deleteBandsByScale(scale.getScaleId());
        insertItemsAndBands(scale);
    }

    /** 领域对象 → insert/update 用的头行 map;顺带校验障碍类型/评估目的 CSV 合法性。 */
    private Map<String, Object> toHeadMap(Scale scale) {
        DisorderType.validateCsv(scale.getDisorderType());   // 单值也按 csv 校验(空/合法码通过)
        AssessmentPurpose.validateCsv(scale.getPurpose());
        Map<String, Object> head = new HashMap<>();
        head.put("scaleId", scale.getScaleId());
        head.put("name", scale.getName());
        head.put("version", scale.getVersion());
        head.put("disorderType", scale.getDisorderType());
        head.put("description", scale.getDescription());
        head.put("purpose", scale.getPurpose());
        head.put("ageMinMonths", scale.getAgeMinMonths());
        head.put("ageMaxMonths", scale.getAgeMaxMonths());
        head.put("adminCost", scale.getAdminCost());
        head.put("hasLocalNorm", scale.getHasLocalNorm());
        head.put("psychometricNotes", scale.getPsychometricNotes());
        return head;
    }

    @Transactional
    public void deleteById(String scaleId) {
        mapper.deleteItemsByScale(scaleId);
        mapper.deleteBandsByScale(scaleId);
        mapper.deleteScale(scaleId);
    }

    private void insertItemsAndBands(Scale scale) {
        insertItemsAndBands(scale.getScaleId(), scale.getItems(),
            scale.getScoringRule() == null ? null : scale.getScoringRule().getBands());
    }

    /** 落一批 items+bands(itemId/batch 取自各对象;整表 update 与 appendBatch 共用)。 */
    private void insertItemsAndBands(String scaleId, List<ScaleItem> items, List<ScoreBand> bands) {
        if (items != null) {
            for (ScaleItem item : items) {
                Map<String, Object> row = new HashMap<>();
                row.put("scaleId", scaleId);
                row.put("itemId", item.getItemId());
                row.put("stem", item.getStem());
                row.put("dimension", item.getDimension());
                row.put("sortOrder", item.getSortOrder());
                row.put("maxScore", item.getMaxScore());
                row.put("batch", item.getBatch());
                mapper.insertItem(row);
            }
        }
        if (bands != null) {
            for (ScoreBand band : bands) {
                Map<String, Object> row = new HashMap<>();
                row.put("scaleId", scaleId);
                row.put("lowerBound", band.getLower());
                row.put("upperBound", band.getUpper());
                row.put("label", band.getLabel());
                row.put("interpretation", band.getInterpretation());
                row.put("batch", band.getBatch());
                mapper.insertBand(row);
            }
        }
    }

    /**
     * 追加一个新批次(不删旧题):批次号 = 现有最大批次+1;itemId 加 b{batch}_ 前缀防跨批冲突;
     * items/bands 的 batch 统一设为新批次号。返回新批次号。
     */
    @Transactional
    public int appendBatch(String scaleId, List<ScaleItem> items, List<ScoreBand> bands) {
        int batch = mapper.findMaxItemBatch(scaleId) + 1;
        List<ScaleItem> batchItems = new ArrayList<>();
        if (items != null) {
            int order = 1;
            for (ScaleItem it : items) {
                batchItems.add(new ScaleItem(
                    "b" + batch + "_q" + order, it.getStem(), it.getDimension(), order, it.getMaxScore(), batch));
                order++;
            }
        }
        List<ScoreBand> batchBands = new ArrayList<>();
        if (bands != null) {
            for (ScoreBand b : bands) {
                batchBands.add(new ScoreBand(b.getLower(), b.getUpper(), b.getLabel(), b.getInterpretation(), batch));
            }
        }
        insertItemsAndBands(scaleId, batchItems, batchBands);
        return batch;
    }

    private List<Scale> toHeadList(List<Map<String, Object>> rows) {
        List<Scale> list = new ArrayList<>();
        for (Map<String, Object> head : rows) {
            list.add(buildScale(head, new ArrayList<>(), null));
        }
        return list;
    }
}
