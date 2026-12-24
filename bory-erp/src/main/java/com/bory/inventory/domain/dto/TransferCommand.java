package com.bory.inventory.domain.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 调拨过账命令：同一事务内完成调出 OUT 与调入 IN
 * <p>
 * 调出余额不足时整单回滚；调出成本作为调入成本，保持移动加权价连续。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class TransferCommand
{
    /** 业务单据主ID */
    private Long docId;

    /** 调拨单号（幂等键组成部分） */
    private String docNo;

    /** 业务类型：字典 erp_inv_tx_type，固定 TRANSFER */
    private String bizType = "TRANSFER";

    /** 调出仓库ID（site.id） */
    private Long fromWarehouseSiteId;

    /** 调入仓库ID（site.id） */
    private Long toWarehouseSiteId;

    /** 业务日期 */
    private LocalDate bizDate;

    /** 过账操作人 */
    private String operator;

    /** 调拨明细行 */
    private List<TransferLine> lines = new ArrayList<>();

    public Long getDocId() { return docId; }
    public void setDocId(Long docId) { this.docId = docId; }

    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public Long getFromWarehouseSiteId() { return fromWarehouseSiteId; }
    public void setFromWarehouseSiteId(Long fromWarehouseSiteId) { this.fromWarehouseSiteId = fromWarehouseSiteId; }

    public Long getToWarehouseSiteId() { return toWarehouseSiteId; }
    public void setToWarehouseSiteId(Long toWarehouseSiteId) { this.toWarehouseSiteId = toWarehouseSiteId; }

    public LocalDate getBizDate() { return bizDate; }
    public void setBizDate(LocalDate bizDate) { this.bizDate = bizDate; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public List<TransferLine> getLines() { return lines; }
    public void setLines(List<TransferLine> lines) { this.lines = lines; }
}
