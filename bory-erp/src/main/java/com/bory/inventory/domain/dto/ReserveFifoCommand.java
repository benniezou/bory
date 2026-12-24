package com.bory.inventory.domain.dto;

import java.math.BigDecimal;

/**
 * FIFO 锁料命令：按物料 + 仓库从可用余额中按创建顺序锁料，可跨多行余额
 * <p>
 * 与 ReserveCommand 的「指定余额行」不同，本命令由库存分配服务自行挑选余额行；
 * 逐行行锁后按权威可用量取数，分配精度固定 4 位小数向下截断。
 * </p>
 *
 * @author bory
 * @date 2026-12-11
 */
public class ReserveFifoCommand
{
    /** 物料ID（material.id） */
    private Long materialId;

    /** 仓库ID（site.id） */
    private Long warehouseSiteId;

    /** 待锁料数量（基本单位） */
    private BigDecimal needQty;

    /** 来源单据类型：SALES_ORDER / PRODUCTION_ORDER / MANUAL */
    private String sourceDocType;

    /** 来源单据主ID */
    private Long sourceDocId;

    /** 来源单据号 */
    private String sourceDocNo;

    /** 来源单据行ID */
    private Long sourceLineId;

    /** 备注 */
    private String remark;

    /** 操作人 */
    private String operator;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public BigDecimal getNeedQty() { return needQty; }
    public void setNeedQty(BigDecimal needQty) { this.needQty = needQty; }

    public String getSourceDocType() { return sourceDocType; }
    public void setSourceDocType(String sourceDocType) { this.sourceDocType = sourceDocType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }
}
