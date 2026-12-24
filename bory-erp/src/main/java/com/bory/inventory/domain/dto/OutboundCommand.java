package com.bory.inventory.domain.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 出库过账命令：生产领料/销售出库/其他出库及采购收货冲销共用
 * <p>
 * 行必须锁定到「仓库+库区+库位+批次+库存状态」的余额行；可用量不足整单回滚。
 * docType + docNo 是幂等键组成部分，同一单据号重复提交不会二次扣减。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class OutboundCommand
{
    /** 单据类型：STOCK_ISSUE 仓库出库 / PURCHASE_RECEIPT 采购收货冲销 */
    private String docType;

    /** 业务单据主ID */
    private Long docId;

    /** 业务单据号（幂等键组成部分） */
    private String docNo;

    /** 业务类型：字典 erp_inv_tx_type，出库固定 ISSUE，冲销为 REVERSAL */
    private String bizType = "ISSUE";

    /** 上游来源单据号 */
    private String sourceDocNo;

    /** 出库仓库ID（site.id，usage=WAREHOUSE） */
    private Long warehouseSiteId;

    /** 业务日期（出库日期） */
    private LocalDate bizDate;

    /** 过账操作人 */
    private String operator;

    /**
     * 允许出库的库存状态集合；为空时仅 AVAILABLE。
     * 专用业务路径（如委外不良退修按 HOLD 出库）须显式追加允许状态，默认不放开。
     */
    private Set<String> allowedStockStatuses;

    /** 出库明细行 */
    private List<OutboundLine> lines = new ArrayList<>();

    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }

    public Long getDocId() { return docId; }
    public void setDocId(Long docId) { this.docId = docId; }

    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public LocalDate getBizDate() { return bizDate; }
    public void setBizDate(LocalDate bizDate) { this.bizDate = bizDate; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public Set<String> getAllowedStockStatuses() { return allowedStockStatuses; }
    public void setAllowedStockStatuses(Set<String> allowedStockStatuses) { this.allowedStockStatuses = allowedStockStatuses; }

    public List<OutboundLine> getLines() { return lines; }
    public void setLines(List<OutboundLine> lines) { this.lines = lines; }
}
