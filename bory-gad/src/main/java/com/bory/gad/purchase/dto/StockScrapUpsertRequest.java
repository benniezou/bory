package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 报废单新建/修改请求。 */
public class StockScrapUpsertRequest {

    private Long id;

    private Long companyId;

    private LocalDateTime scrapDate;

    private Long applicantId;

    private String scrapReason;

    /** DISCARD/RECYCLE/OTHER */
    private String disposalMethod;

    private String remark;

    private List<StockScrapLineInput> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getScrapDate() { return scrapDate; }
    public void setScrapDate(LocalDateTime scrapDate) { this.scrapDate = scrapDate; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getScrapReason() { return scrapReason; }
    public void setScrapReason(String scrapReason) { this.scrapReason = scrapReason; }
    public String getDisposalMethod() { return disposalMethod; }
    public void setDisposalMethod(String disposalMethod) { this.disposalMethod = disposalMethod; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<StockScrapLineInput> getLines() { return lines; }
    public void setLines(List<StockScrapLineInput> lines) { this.lines = lines; }
}
