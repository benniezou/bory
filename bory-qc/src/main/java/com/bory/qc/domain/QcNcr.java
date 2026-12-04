package com.bory.qc.domain;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 不合格品单 NCR，对应数据库表 quality_ncr
 * <p>
 * 检验判定产生冻结数量时自动生成，qty_ng = qty_hold = 冻结总数。
 * 处置方式驱动库存 HOLD 余额转换：RTV/SCRAP → REJECTED，CONCESSION → AVAILABLE；
 * source_stock_id 指向单一来源余额行，多库位场景为空，处置时按检验批链接逐行处理。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("quality_ncr")
public class QcNcr extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 不合格品单号（NCR + yyyyMMdd + 4位流水） */
    private String ncrNo;

    /** 关联检验批ID（quality_insp_lot.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspId;

    /** 来源库存余额ID（inv_balance.id，多库位时为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceStockId;

    /** 来源环节：IQC/IPQC/FQC/CUSTOMER/STOCK */
    private String sourceType;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 仓库批次ID（inv_lot.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inventoryLotId;

    /** 批次号快照 */
    private String batchNo;

    /** 所在仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseId;

    /** 所在库位ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationId;

    /** 责任供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 不合格总数量 */
    private BigDecimal qtyNg;

    /** 当前已冻结隔离数量 */
    private BigDecimal qtyHold;

    /** 已完成处置数量 */
    private BigDecimal qtyDisposed;

    /** 严重程度：CR/MAJOR/MINOR */
    private String defectLevel;

    /** 不合格现象描述 */
    private String defectSummary;

    /** 原因归类：SUPPLIER/MATERIAL/PROCESS/EQUIPMENT/HUMAN */
    private String rootCauseType;

    /** 根本原因分析 */
    private String rootCauseDesc;

    /** 处置方式：PENDING/RTV/REWORK/CONCESSION/SCRAP/DOWNGRADE */
    private String dispositionType;

    /** MRB评审意见 */
    private String dispositionOpinion;

    /** 单据状态：OPEN/REVIEWING/DISPOSING/CLOSED */
    private String ncrStatus;

    /** 当前处理人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long handlerId;

    /** 当前处理人姓名 */
    private String handlerName;

    /** 关闭时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date closedAt;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNcrNo() { return ncrNo; }
    public void setNcrNo(String ncrNo) { this.ncrNo = ncrNo; }

    public Long getInspId() { return inspId; }
    public void setInspId(Long inspId) { this.inspId = inspId; }

    public Long getSourceStockId() { return sourceStockId; }
    public void setSourceStockId(Long sourceStockId) { this.sourceStockId = sourceStockId; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public Long getInventoryLotId() { return inventoryLotId; }
    public void setInventoryLotId(Long inventoryLotId) { this.inventoryLotId = inventoryLotId; }

    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }

    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }

    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public BigDecimal getQtyNg() { return qtyNg; }
    public void setQtyNg(BigDecimal qtyNg) { this.qtyNg = qtyNg; }

    public BigDecimal getQtyHold() { return qtyHold; }
    public void setQtyHold(BigDecimal qtyHold) { this.qtyHold = qtyHold; }

    public BigDecimal getQtyDisposed() { return qtyDisposed; }
    public void setQtyDisposed(BigDecimal qtyDisposed) { this.qtyDisposed = qtyDisposed; }

    public String getDefectLevel() { return defectLevel; }
    public void setDefectLevel(String defectLevel) { this.defectLevel = defectLevel; }

    public String getDefectSummary() { return defectSummary; }
    public void setDefectSummary(String defectSummary) { this.defectSummary = defectSummary; }

    public String getRootCauseType() { return rootCauseType; }
    public void setRootCauseType(String rootCauseType) { this.rootCauseType = rootCauseType; }

    public String getRootCauseDesc() { return rootCauseDesc; }
    public void setRootCauseDesc(String rootCauseDesc) { this.rootCauseDesc = rootCauseDesc; }

    public String getDispositionType() { return dispositionType; }
    public void setDispositionType(String dispositionType) { this.dispositionType = dispositionType; }

    public String getDispositionOpinion() { return dispositionOpinion; }
    public void setDispositionOpinion(String dispositionOpinion) { this.dispositionOpinion = dispositionOpinion; }

    public String getNcrStatus() { return ncrStatus; }
    public void setNcrStatus(String ncrStatus) { this.ncrStatus = ncrStatus; }

    public Long getHandlerId() { return handlerId; }
    public void setHandlerId(Long handlerId) { this.handlerId = handlerId; }

    public String getHandlerName() { return handlerName; }
    public void setHandlerName(String handlerName) { this.handlerName = handlerName; }

    public Date getClosedAt() { return closedAt; }
    public void setClosedAt(Date closedAt) { this.closedAt = closedAt; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
