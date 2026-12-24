package com.bory.mes.production.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产工单用料需求，对应数据库表 production_order_material
 * <p>
 * 建单时按「已发布 + 默认版本」制造 BOM 单层展开：
 * unit_usage_qty = 分子 / 分母 / BOM 基准产出量（6 位），
 * required_qty = plan_qty × unit_usage_qty × (1 + scrap_rate / 100)，保留 4 位小数。
 * 损耗率与 material_bom_item.scrap_rate 同口径，是百分数（2.5000 代表 2.5%），不是小数。
 * 数量四列（reserved/issued/returned）分别由下达锁料、领料过账、退料回写，
 * 未领数量 = required − issued + returned 不落生成列，由查询侧计算。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("production_order_material")
public class ProductionOrderMaterial extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工单ID（production_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moId;

    /** 行号（同 BOM 行号口径，10 步进） */
    private Integer lineNo;

    /** 用料物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本单位ID（sys_dict_data.dict_code） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 单层单耗（不含损耗，6 位小数） */
    private BigDecimal unitUsageQty;

    /** 工艺损耗率（%，与 BOM 同口径，2.5000 代表 2.5%） */
    private BigDecimal scrapRate;

    /** 需求数量 = 计划数量 × 单耗 × (1 + 损耗率/100) */
    private BigDecimal requiredQty;

    /** 已预占数量（下达锁料回写） */
    private BigDecimal reservedQty;

    /** 已领料数量（领料过账回写） */
    private BigDecimal issuedQty;

    /** 已退料数量（退料回写，可空 0） */
    private BigDecimal returnedQty;

    /** 发料仓库地点ID（site.id，usage=WAREHOUSE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long issueWarehouseSiteId;

    /** 发料仓库名称快照 */
    private String issueWarehouseName;

    /** 供料方式：字典 erp_mo_supply_type（PICK 领料 / BACKFLUSH 倒冲） */
    private String supplyType;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 未领数量 = 需求 − 已领 + 已退（非数据库字段，查询侧计算，表内不落生成列） */
    @TableField(exist = false)
    private BigDecimal unissuedQty;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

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

    public BigDecimal getUnitUsageQty() { return unitUsageQty; }
    public void setUnitUsageQty(BigDecimal unitUsageQty) { this.unitUsageQty = unitUsageQty; }

    public BigDecimal getScrapRate() { return scrapRate; }
    public void setScrapRate(BigDecimal scrapRate) { this.scrapRate = scrapRate; }

    public BigDecimal getRequiredQty() { return requiredQty; }
    public void setRequiredQty(BigDecimal requiredQty) { this.requiredQty = requiredQty; }

    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }

    public BigDecimal getIssuedQty() { return issuedQty; }
    public void setIssuedQty(BigDecimal issuedQty) { this.issuedQty = issuedQty; }

    public BigDecimal getReturnedQty() { return returnedQty; }
    public void setReturnedQty(BigDecimal returnedQty) { this.returnedQty = returnedQty; }

    public Long getIssueWarehouseSiteId() { return issueWarehouseSiteId; }
    public void setIssueWarehouseSiteId(Long issueWarehouseSiteId) { this.issueWarehouseSiteId = issueWarehouseSiteId; }

    public String getIssueWarehouseName() { return issueWarehouseName; }
    public void setIssueWarehouseName(String issueWarehouseName) { this.issueWarehouseName = issueWarehouseName; }

    public String getSupplyType() { return supplyType; }
    public void setSupplyType(String supplyType) { this.supplyType = supplyType; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public BigDecimal getUnissuedQty() { return unissuedQty; }
    public void setUnissuedQty(BigDecimal unissuedQty) { this.unissuedQty = unissuedQty; }
}
