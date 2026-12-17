package com.bory.gad.resource.exchange.dto;

import java.util.List;

/** 办公资源导入批次新增请求（gad_resource_import_batch）。 */
public class ResourceImportBatchCreateRequest {

    private Long companyId;

    /** INDIVIDUAL/BATCH/SHARED */
    private String importType;

    private String fileName;

    private Long fileRelationId;

    private String fileHash;

    private List<ResourceImportLineRequest> lines;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getImportType() { return importType; }
    public void setImportType(String importType) { this.importType = importType; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }
    public List<ResourceImportLineRequest> getLines() { return lines; }
    public void setLines(List<ResourceImportLineRequest> lines) { this.lines = lines; }
}
