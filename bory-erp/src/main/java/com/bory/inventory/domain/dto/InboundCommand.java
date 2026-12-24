package com.bory.inventory.domain.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 入库过账命令：采购收货单与仓库入库单共用的台账写入口
 * <p>
 * 只描述"哪个单据、哪个仓库、写了哪些行"，不关心上游单据形态。
 * docType + docNo 是幂等键的一部分，同一单据号重复提交不会二次加库存。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class InboundCommand
{
    /** 单据类型：PURCHASE_RECEIPT 采购收货 / STOCK_RECEIPT 仓库入库 */
    private String docType;

    /** 业务单据主ID */
    private Long docId;

    /** 业务单据号（幂等键组成部分） */
    private String docNo;

    /** 业务类型：字典 erp_inv_tx_type，入库固定 RECEIPT */
    private String bizType = "RECEIPT";

    /** 上游来源单据号（采购入库为 PO 号） */
    private String sourceDocNo;

    /** 供应商ID */
    private Long supplierId;

    /** 入库仓库ID（site.id，usage=WAREHOUSE） */
    private Long warehouseSiteId;

    /** 业务日期（入库日期） */
    private LocalDate bizDate;

    /** 过账操作人 */
    private String operator;

    /** 入库明细行 */
    private List<InboundLine> lines = new ArrayList<>();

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

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public LocalDate getBizDate() { return bizDate; }
    public void setBizDate(LocalDate bizDate) { this.bizDate = bizDate; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public List<InboundLine> getLines() { return lines; }
    public void setLines(List<InboundLine> lines) { this.lines = lines; }
}
