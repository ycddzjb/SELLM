package com.sellm.scale.dto;

import java.util.List;

/** AI 生成题目草案结果:题目 + 按满分自动切的默认分段(供计分),超管可编辑后落库。 */
public class GeneratedItemsResult {
    private List<ScaleItemDto> items;
    private List<ScoreBandDto> bands;

    public GeneratedItemsResult() {}

    public GeneratedItemsResult(List<ScaleItemDto> items, List<ScoreBandDto> bands) {
        this.items = items;
        this.bands = bands;
    }

    public List<ScaleItemDto> getItems() { return items; }
    public void setItems(List<ScaleItemDto> items) { this.items = items; }
    public List<ScoreBandDto> getBands() { return bands; }
    public void setBands(List<ScoreBandDto> bands) { this.bands = bands; }
}
