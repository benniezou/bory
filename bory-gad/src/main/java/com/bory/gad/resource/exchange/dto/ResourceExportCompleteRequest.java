package com.bory.gad.resource.exchange.dto;

import java.time.LocalDateTime;

/** 办公资源导出任务完成请求。 */
public class ResourceExportCompleteRequest {

    private Integer totalRows;

    private Long fileRelationId;

    private LocalDateTime expireAt;

    public Integer getTotalRows() { return totalRows; }
    public void setTotalRows(Integer totalRows) { this.totalRows = totalRows; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
}
