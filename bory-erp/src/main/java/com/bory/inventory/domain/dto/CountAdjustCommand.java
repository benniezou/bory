package com.bory.inventory.domain.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 盘点调账命令：按快照差异生成盘盈入库 / 盘亏出库
 *
 * @author bory
 * @date 2026-11-30
 */
public class CountAdjustCommand
{
    /** 盘点单主ID */
    private Long docId;

    /** 盘点单号（幂等键组成部分） */
    private String docNo;

    /** 业务类型：字典 erp_inv_tx_type，固定 STOCKTAKE */
    private String bizType = "STOCKTAKE";

    /** 盘点仓库ID（site.id） */
    private Long warehouseSiteId;

    /** 业务日期（盘点基准日） */
    private LocalDate bizDate;

    /** 过账操作人 */
    private String operator;

    /** 盘点差异行（实盘已录入） */
    private List<CountAdjustLine> lines = new ArrayList<>();

    public Long getDocId() { return docId; }
    public void setDocId(Long docId) { this.docId = docId; }

    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public LocalDate getBizDate() { return bizDate; }
    public void setBizDate(LocalDate bizDate) { this.bizDate = bizDate; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public List<CountAdjustLine> getLines() { return lines; }
    public void setLines(List<CountAdjustLine> lines) { this.lines = lines; }
}
