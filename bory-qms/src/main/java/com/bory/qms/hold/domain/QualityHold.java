package com.bory.qms.hold.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 质量冻结控制记录，对应数据库表 qm_quality_hold
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_quality_hold")
public class QualityHold implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 质量冻结单号 */
    private String holdNo;

    /** 来源不合格单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ncrId;

    /** 冻结范围：LOT/DEFECT_QTY/SELECTED_QTY */
    private String holdScope;

    /** 库存对象类型：RECEIPT_LINE/INVENTORY_LOT/WIP_LOT/FINISHED_LOT/OTHER */
    private String inventoryRefType;

    /** 库存批次/收货明细/在制批次等业务记录ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inventoryRefId;

    /** 物料/产品ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 批次号 */
    private String batchNo;

    /** 仓库ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseId;

    /** 库位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationId;

    /** 冻结数量 */
    private BigDecimal holdQty;

    /** 已授权释放数量 */
    private BigDecimal releasedQty;

    /** 状态：HELD/PARTIAL_RELEASE/RELEASED/CANCELLED */
    private String holdStatus;

    /** 冻结原因 */
    private String holdReason;

    /** 冻结发起人ID/系统账号ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long heldBy;

    /** 冻结时间 */
    private Date heldAt;

    /** 最近释放授权人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lastReleaseBy;

    /** 最近释放时间 */
    private Date lastReleaseAt;

    /** 创建时间 */
    private Date createdAt;

    /** 更新时间 */
    private Date updatedAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getHoldNo()
    {
        return holdNo;
    }

    public void setHoldNo(String holdNo)
    {
        this.holdNo = holdNo;
    }

    public Long getNcrId()
    {
        return ncrId;
    }

    public void setNcrId(Long ncrId)
    {
        this.ncrId = ncrId;
    }

    public String getHoldScope()
    {
        return holdScope;
    }

    public void setHoldScope(String holdScope)
    {
        this.holdScope = holdScope;
    }

    public String getInventoryRefType()
    {
        return inventoryRefType;
    }

    public void setInventoryRefType(String inventoryRefType)
    {
        this.inventoryRefType = inventoryRefType;
    }

    public Long getInventoryRefId()
    {
        return inventoryRefId;
    }

    public void setInventoryRefId(Long inventoryRefId)
    {
        this.inventoryRefId = inventoryRefId;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getBatchNo()
    {
        return batchNo;
    }

    public void setBatchNo(String batchNo)
    {
        this.batchNo = batchNo;
    }

    public Long getWarehouseId()
    {
        return warehouseId;
    }

    public void setWarehouseId(Long warehouseId)
    {
        this.warehouseId = warehouseId;
    }

    public Long getLocationId()
    {
        return locationId;
    }

    public void setLocationId(Long locationId)
    {
        this.locationId = locationId;
    }

    public BigDecimal getHoldQty()
    {
        return holdQty;
    }

    public void setHoldQty(BigDecimal holdQty)
    {
        this.holdQty = holdQty;
    }

    public BigDecimal getReleasedQty()
    {
        return releasedQty;
    }

    public void setReleasedQty(BigDecimal releasedQty)
    {
        this.releasedQty = releasedQty;
    }

    public String getHoldStatus()
    {
        return holdStatus;
    }

    public void setHoldStatus(String holdStatus)
    {
        this.holdStatus = holdStatus;
    }

    public String getHoldReason()
    {
        return holdReason;
    }

    public void setHoldReason(String holdReason)
    {
        this.holdReason = holdReason;
    }

    public Long getHeldBy()
    {
        return heldBy;
    }

    public void setHeldBy(Long heldBy)
    {
        this.heldBy = heldBy;
    }

    public Date getHeldAt()
    {
        return heldAt;
    }

    public void setHeldAt(Date heldAt)
    {
        this.heldAt = heldAt;
    }

    public Long getLastReleaseBy()
    {
        return lastReleaseBy;
    }

    public void setLastReleaseBy(Long lastReleaseBy)
    {
        this.lastReleaseBy = lastReleaseBy;
    }

    public Date getLastReleaseAt()
    {
        return lastReleaseAt;
    }

    public void setLastReleaseAt(Date lastReleaseAt)
    {
        this.lastReleaseAt = lastReleaseAt;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt()
    {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt)
    {
        this.updatedAt = updatedAt;
    }
}
