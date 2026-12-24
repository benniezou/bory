package com.bory.gad.visitor.vo;

/** 访客导入明细出参。 */
public class VisitorImportLineVO {

    private String id;

    private String batchId;

    private Integer lineNo;

    private String sourceKey;

    private String sourceSnapshot;

    private String normalizedSnapshot;

    private String targetVisitorId;

    private String lineStatus;

    private String errorMessage;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getSourceKey() { return sourceKey; }
    public void setSourceKey(String sourceKey) { this.sourceKey = sourceKey; }
    public String getSourceSnapshot() { return sourceSnapshot; }
    public void setSourceSnapshot(String sourceSnapshot) { this.sourceSnapshot = sourceSnapshot; }
    public String getNormalizedSnapshot() { return normalizedSnapshot; }
    public void setNormalizedSnapshot(String normalizedSnapshot) { this.normalizedSnapshot = normalizedSnapshot; }
    public String getTargetVisitorId() { return targetVisitorId; }
    public void setTargetVisitorId(String targetVisitorId) { this.targetVisitorId = targetVisitorId; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
