package com.bory.inventory.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;

/**
 * 即时库存余额，对应数据库表 inv_balance
 * <p>
 * 六维唯一：物料 + 仓库 + 库区 + 库位 + 批次 + 库存状态。五种库存状态各自成行，
 * 品质状态变更表现为两张余额之间的加减，不做覆盖改写，流水因此可完整回放。
 * 仓库/库区/库位均为 site 地点树节点 ID，名称与编码冗余存储，列表查询免 join。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_balance")
public class InventoryBalance extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID（字典 erp_material_unit 的 dict_code） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本计量单位名称快照 */
    private String baseUom;

    /** 仓库ID（site.id，usage=WAREHOUSE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 仓库名称快照 */
    private String warehouseName;

    /** 库区ID（site.id，usage=ZONE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    /** 库区名称快照 */
    private String zoneName;

    /** 库位ID（site.id，usage=BIN） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    /** 库位编码快照 */
    private String locationCode;

    /** 库位名称快照 */
    private String locationName;

    /** 批次ID（无批次物料为0） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lotId;

    /** 批次号（无批次物料为空串） */
    private String lotNo;

    /** 库存状态：字典 erp_inv_stock_status（IQC_PENDING/AVAILABLE/REJECTED/HOLD/SCRAP） */
    private String stockStatus;

    /** 在库数量（基本单位） */
    private BigDecimal onHandQty;

    /** 预留数量（基本单位） */
    private BigDecimal reservedQty;

    /** 冻结数量（基本单位） */
    private BigDecimal frozenQty;

    /** 可用数量（=在库-预留-冻结） */
    private BigDecimal availableQty;

    /** 移动加权单位成本 */
    private BigDecimal unitCost;

    /** 最近来源业务类型 */
    private String lastSourceType;

    /** 最近来源单据号 */
    private String lastSourceNo;

    /** 版本号（每次过账 +1，仅用于排查并发覆盖，不参与乐观锁） */
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public String getZoneName() { return zoneName; }
    public void setZoneName(String zoneName) { this.zoneName = zoneName; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    public Long getLotId() { return lotId; }
    public void setLotId(Long lotId) { this.lotId = lotId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }

    public BigDecimal getOnHandQty() { return onHandQty; }
    public void setOnHandQty(BigDecimal onHandQty) { this.onHandQty = onHandQty; }

    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }

    public BigDecimal getFrozenQty() { return frozenQty; }
    public void setFrozenQty(BigDecimal frozenQty) { this.frozenQty = frozenQty; }

    public BigDecimal getAvailableQty() { return availableQty; }
    public void setAvailableQty(BigDecimal availableQty) { this.availableQty = availableQty; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }

    public String getLastSourceType() { return lastSourceType; }
    public void setLastSourceType(String lastSourceType) { this.lastSourceType = lastSourceType; }

    public String getLastSourceNo() { return lastSourceNo; }
    public void setLastSourceNo(String lastSourceNo) { this.lastSourceNo = lastSourceNo; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
