package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 调拨单新建/修改请求：单号、状态、审计列由服务端写入。 */
public class StockTransferUpsertRequest {

    private Long id;

    private Long companyId;

    private LocalDateTime transferDate;

    private Long sourceLocationId;

    private Long targetLocationId;

    private Long applicantId;

    private String transferReason;

    private String remark;

    private List<StockTransferLineInput> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getTransferDate() { return transferDate; }
    public void setTransferDate(LocalDateTime transferDate) { this.transferDate = transferDate; }
    public Long getSourceLocationId() { return sourceLocationId; }
    public void setSourceLocationId(Long sourceLocationId) { this.sourceLocationId = sourceLocationId; }
    public Long getTargetLocationId() { return targetLocationId; }
    public void setTargetLocationId(Long targetLocationId) { this.targetLocationId = targetLocationId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getTransferReason() { return transferReason; }
    public void setTransferReason(String transferReason) { this.transferReason = transferReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<StockTransferLineInput> getLines() { return lines; }
    public void setLines(List<StockTransferLineInput> lines) { this.lines = lines; }
}
