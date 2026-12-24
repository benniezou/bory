package com.bory.gad.resource.usage.dto;

import java.util.List;

/**
 * 办公资源维护项目明细整体替换请求。
 */
public class ResourceMaintenanceLinesRequest {

    private List<ResourceMaintenanceLineRequest> lines;

    public List<ResourceMaintenanceLineRequest> getLines() {
        return lines;
    }

    public void setLines(List<ResourceMaintenanceLineRequest> lines) {
        this.lines = lines;
    }
}
