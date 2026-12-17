package com.bory.gad.resource.exchange.dto;

import java.util.List;

/** 办公资源导入明细整体替换请求。 */
public class ResourceImportLinesRequest {

    private List<ResourceImportLineRequest> lines;

    public List<ResourceImportLineRequest> getLines() { return lines; }
    public void setLines(List<ResourceImportLineRequest> lines) { this.lines = lines; }
}
