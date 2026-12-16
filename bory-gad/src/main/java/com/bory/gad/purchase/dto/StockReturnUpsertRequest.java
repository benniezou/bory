package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 退库单新建/修改请求。
 *
 * <p>本接口只产生 STOCK_RETURN（库存退库）；ACCEPTANCE_RETURN（验收退货）由验收线写
 * {@code gad_receipt_line.return_type}，不在本入口。检查结论（accepted/rejected/quality）
 * 走独立的检查动作请求体，不在 upsert 里携带，防止「先入账后检查」。
 */
public class StockReturnUpsertRequest {

    private Long id;

    private Long companyId;

    private LocalDateTime returnDate;

    /** 来源领用单ID，必填（02.2.3 D01：不允许无来源退库） */
    private Long issueId;

    private Long returnerId;

    private String returnReason;

    private String remark;

    private List<StockReturnLineInput> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDateTime returnDate) { this.returnDate = returnDate; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public Long getReturnerId() { return returnerId; }
    public void setReturnerId(Long returnerId) { this.returnerId = returnerId; }
    public String getReturnReason() { return returnReason; }
    public void setReturnReason(String returnReason) { this.returnReason = returnReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<StockReturnLineInput> getLines() { return lines; }
    public void setLines(List<StockReturnLineInput> lines) { this.lines = lines; }
}
