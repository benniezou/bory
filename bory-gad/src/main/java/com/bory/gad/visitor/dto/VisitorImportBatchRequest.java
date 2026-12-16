package com.bory.gad.visitor.dto;

import java.util.List;

/** 访客导入批次上传预检请求（单批最多 2000 行，仅低敏字段）。 */
public class VisitorImportBatchRequest {

    private Long companyId;

    /** 原始文件附件关系ID */
    private Long fileRelationId;

    private List<VisitorImportRowInput> rows;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public List<VisitorImportRowInput> getRows() { return rows; }
    public void setRows(List<VisitorImportRowInput> rows) { this.rows = rows; }
}
