package com.bory.customer.contract.domain;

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
 * 客户销售合约明细，对应数据库表 customer_contract_line
 * <p>
 * 不存「累计接单量」冗余列：占用数量由 sales_order_line 按 contract_line_id 实时聚合，
 * 软删或作废的订单不计入。occupiedQty/availableQty 为查询返回字段，不落库。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("customer_contract_line")
public class CustomerContractLine extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 合约主ID（customer_contract.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long contractId;

    /** 行号（10/20/30 步进） */
    private Integer lineNo;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID（字典 erp_material_unit） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 合约约定总数量（必须大于0） */
    private BigDecimal contractQty;

    /** 合约单价（含税/未税由 isTaxIncluded 标记） */
    private BigDecimal contractPrice;

    /** 单价含税标记（0未税 1含税） */
    private String isTaxIncluded;

    /** 是否禁止导入销售订单（0允许 1禁止） */
    private String importForbidden;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 已占用数量（销售订单动态聚合，非数据库字段） */
    @TableField(exist = false)
    private BigDecimal occupiedQty;

    /** 剩余可用数量 = contract_qty - occupied_qty（非数据库字段） */
    @TableField(exist = false)
    private BigDecimal availableQty;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }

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

    public BigDecimal getContractQty() { return contractQty; }
    public void setContractQty(BigDecimal contractQty) { this.contractQty = contractQty; }

    public BigDecimal getContractPrice() { return contractPrice; }
    public void setContractPrice(BigDecimal contractPrice) { this.contractPrice = contractPrice; }

    public String getIsTaxIncluded() { return isTaxIncluded; }
    public void setIsTaxIncluded(String isTaxIncluded) { this.isTaxIncluded = isTaxIncluded; }

    public String getImportForbidden() { return importForbidden; }
    public void setImportForbidden(String importForbidden) { this.importForbidden = importForbidden; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public BigDecimal getOccupiedQty() { return occupiedQty; }
    public void setOccupiedQty(BigDecimal occupiedQty) { this.occupiedQty = occupiedQty; }

    public BigDecimal getAvailableQty() { return availableQty; }
    public void setAvailableQty(BigDecimal availableQty) { this.availableQty = availableQty; }
}
