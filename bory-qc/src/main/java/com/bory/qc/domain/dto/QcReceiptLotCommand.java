package com.bory.qc.domain.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 收货触发建批命令
 * <p>
 * 一次收货过账后调用一次：收货主档快照 + 需检行集合。
 * 幂等键按「QC:LOT:收货单ID:收货明细ID」生成，重复触发时唯一键冲突自动跳过。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcReceiptLotCommand
{
    /** 来源类型：V1 固定 PURCHASE_RECEIPT */
    public static final String SOURCE_TYPE_PURCHASE_RECEIPT = "PURCHASE_RECEIPT";

    /** 收货单ID（quality_insp_lot.source_id） */
    private Long receiptId;

    /** 收货单号快照 */
    private String receiptNo;

    /** 供应商ID */
    private Long supplierId;

    /** 供应商名称快照 */
    private String supplierName;

    /** 过账操作人（写入审计列与检验员名称） */
    private String operator;

    /** 需检收货行 */
    private List<QcReceiptLotLine> lines = new ArrayList<>();

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public List<QcReceiptLotLine> getLines() { return lines; }
    public void setLines(List<QcReceiptLotLine> lines) { this.lines = lines; }
}
