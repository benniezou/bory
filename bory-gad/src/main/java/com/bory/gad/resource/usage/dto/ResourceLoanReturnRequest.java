package com.bory.gad.resource.usage.dto;

import java.util.List;

/**
 * 办公资源归还验收请求。
 */
public class ResourceLoanReturnRequest {

    private List<ResourceLoanReturnLineRequest> lines;

    public List<ResourceLoanReturnLineRequest> getLines() {
        return lines;
    }

    public void setLines(List<ResourceLoanReturnLineRequest> lines) {
        this.lines = lines;
    }
}
