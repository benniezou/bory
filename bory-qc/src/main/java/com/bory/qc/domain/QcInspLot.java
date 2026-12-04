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
 * 检验批主表，对应数据库表 quality_insp_lot
 * <p>
 * 一个来源单据行 × 一个库存维度 = 一个检验批。来源业务触发时按
 * idempotency_key（QC:LOT:&lt;sourceId&gt;:&lt;sourceLineId&gt;）防重复建批；
 * 判定完成后 insp_status=COMPLETED，并由库存模块同步执行状态转换。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("quality_insp_lot")
public class QcInspLot extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验单号（IQC + yyyyMMdd + 4位流水） */
    private String inspNo;

    /** 检验类型：IQC/IPQC/FQC/OQC/RQC */
    private String inspType;

    /** 检验轮次（V1 固定 1，复检递增） */
    private Integer inspectionRound;

    /** 匹配的标准基线ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baselineId;

    /** 来源单据类型：PURCHASE_RECEIPT/PROD_ORDER/SALES_DELIVERY/STOCK_RECHECK */
    private String sourceType;

    /** 来源单据主表ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 来源单据编号快照 */
    private String sourceNo;

    /** 来源单据明细ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceLineId;

    /** 来源单据行号快照 */
    private String sourceLineNo;

    /** 供应商ID（IQC 场景） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 供应商名称快照 */
    private String supplierName;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 计量单位 */
    private String unit;

    /** 仓库ID（site.id，usage=WAREHOUSE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseId;

    /** 仓库编码快照 */
    private String whCode;

    /** 主收货库位ID（site.id，usage=BIN） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationId;

    /** 仓库批次ID（inv_lot.id，无批次为0） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inventoryLotId;

    /** 批次号快照 */
    private String batchNo;

    /** 报检总数量 */
    private BigDecimal totalQty;

    /** 应抽检数量 */
    private BigDecimal sampleQty;

    /** 判定合格数量 */
    private BigDecimal qtyPass;

    /** 判定不合格数量 */
    private BigDecimal qtyRej;

    /** 已通知仓库实际放行总数 */
    private BigDecimal releaseQty;

    /** 检验单状态：PENDING/IN_PROGRESS/COMPLETED/CANCELLED */
    private String inspStatus;

    /** 质量判定结论：NONE/PASS/PARTIAL_PASS/REJECT/CONCESSION */
    private String inspResult;

    /** 预计检验完成放行时间（供 MRP 未来供应） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expectedReleaseAt;

    /** 库存放行状态：NOT_RELEASED/PARTIAL_RELEASED/RELEASED/FAILED */
    private String releaseStatus;

    /** 最近一次执行库存放行时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastReleaseAt;

    /** 检验员ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectorId;

    /** 检验员姓名 */
    private String inspectorName;

    /** 检验完成判定时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date inspectedAt;

    /** 来源业务触发幂等键（防重复建批） */
    private String idempotencyKey;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getInspNo() { return inspNo; }
    public void setInspNo(String inspNo) { this.inspNo = inspNo; }

    public String getInspType() { return inspType; }
    public void setInspType(String inspType) { this.inspType = inspType; }

    public Integer getInspectionRound() { return inspectionRound; }
    public void setInspectionRound(Integer inspectionRound) { this.inspectionRound = inspectionRound; }

    public Long getBaselineId() { return baselineId; }
    public void setBaselineId(Long baselineId) { this.baselineId = baselineId; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }

    public String getSourceNo() { return sourceNo; }
    public void setSourceNo(String sourceNo) { this.sourceNo = sourceNo; }

    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }

    public String getSourceLineNo() { return sourceLineNo; }
    public void setSourceLineNo(String sourceLineNo) { this.sourceLineNo = sourceLineNo; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }

    public String getWhCode() { return whCode; }
    public void setWhCode(String whCode) { this.whCode = whCode; }

    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }

    public Long getInventoryLotId() { return inventoryLotId; }
    public void setInventoryLotId(Long inventoryLotId) { this.inventoryLotId = inventoryLotId; }

    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }

    public BigDecimal getTotalQty() { return totalQty; }
    public void setTotalQty(BigDecimal totalQty) { this.totalQty = totalQty; }

    public BigDecimal getSampleQty() { return sampleQty; }
    public void setSampleQty(BigDecimal sampleQty) { this.sampleQty = sampleQty; }

    public BigDecimal getQtyPass() { return qtyPass; }
    public void setQtyPass(BigDecimal qtyPass) { this.qtyPass = qtyPass; }

    public BigDecimal getQtyRej() { return qtyRej; }
    public void setQtyRej(BigDecimal qtyRej) { this.qtyRej = qtyRej; }

    public BigDecimal getReleaseQty() { return releaseQty; }
    public void setReleaseQty(BigDecimal releaseQty) { this.releaseQty = releaseQty; }

    public String getInspStatus() { return inspStatus; }
    public void setInspStatus(String inspStatus) { this.inspStatus = inspStatus; }

    public String getInspResult() { return inspResult; }
    public void setInspResult(String inspResult) { this.inspResult = inspResult; }

    public Date getExpectedReleaseAt() { return expectedReleaseAt; }
    public void setExpectedReleaseAt(Date expectedReleaseAt) { this.expectedReleaseAt = expectedReleaseAt; }

    public String getReleaseStatus() { return releaseStatus; }
    public void setReleaseStatus(String releaseStatus) { this.releaseStatus = releaseStatus; }

    public Date getLastReleaseAt() { return lastReleaseAt; }
    public void setLastReleaseAt(Date lastReleaseAt) { this.lastReleaseAt = lastReleaseAt; }

    public Long getInspectorId() { return inspectorId; }
    public void setInspectorId(Long inspectorId) { this.inspectorId = inspectorId; }

    public String getInspectorName() { return inspectorName; }
    public void setInspectorName(String inspectorName) { this.inspectorName = inspectorName; }

    public Date getInspectedAt() { return inspectedAt; }
    public void setInspectedAt(Date inspectedAt) { this.inspectedAt = inspectedAt; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
