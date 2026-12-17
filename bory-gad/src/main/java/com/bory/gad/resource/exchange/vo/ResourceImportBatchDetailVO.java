package com.bory.gad.resource.exchange.vo;

import java.util.ArrayList;
import java.util.List;

/** 办公资源导入批次详情视图（含明细）。 */
public class ResourceImportBatchDetailVO extends ResourceImportBatchVO {

    private List<ResourceImportLineVO> lines = new ArrayList<>();

    public List<ResourceImportLineVO> getLines() { return lines; }
    public void setLines(List<ResourceImportLineVO> lines) { this.lines = lines; }
}
