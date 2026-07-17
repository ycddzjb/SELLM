package com.sellm.scale.dto;

import java.util.List;

/** AI 生成量表题目请求:count 题数(1..50);dimensions 可选覆盖维度,空则用量表现有维度。 */
public class GenerateItemsRequest {
    private int count = 10;
    private List<String> dimensions;

    public int getCount() { return count; }
    public void setCount(int count) { this.count = count; }
    public List<String> getDimensions() { return dimensions; }
    public void setDimensions(List<String> dimensions) { this.dimensions = dimensions; }
}
