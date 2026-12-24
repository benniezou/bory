package com.bory.purchase.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 采购申请明细表，对应数据库表 purchase_requisition_item
 * <p>
 * 明细不设逻辑删除：主档改明细采用「删旧行、插新行」，行号按 10 递增，
 * 与订单/收货明细的 line_no 口径一致。material_code / material_name / spec_model /
 * unit_name 四个字段只在查询时由 PurchaseInfoFiller 回填，不落库。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("purchase_requisition_item")
public class PurchaseRequisitionItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购申请主表ID */
    private Long prId;

    /** 行号（10/20/30…） */
    private Integer lineNo;

    /** 物料ID（material.id） */
    @NotNull(message = "明细物料不能为空")
    private Long materialId;

    /** 计量单位ID：存字典 erp_material_unit 的 dict_code，与 material.base_unit_id 口径一致 */
    @NotNull(message = "明细计量单位不能为空")
    private Long unitId;

    /** 申请数量 */
    @NotNull(message = "申请数量不能为空")
    @DecimalMin(value = "0.000001", message = "申请数量必须大于 0")
    private BigDecimal applyQty;

    /** 已转采购订单数量 */
    private BigDecimal orderedQty;

    /** 预计含税单价 */
    private BigDecimal estimatedPrice;

    /** 建议供应商ID（supplier.id） */
    private Long suggestSupplierId;

    /** 行期望到货日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 行状态（0待转单 1部分转单 2已完成 3已关闭） */
    private String lineStatus;

    /** 物料编码，查询时回填 */
    @TableField(exist = false)
    private String materialCode;

    /** 物料名称，查询时回填 */
    @TableField(exist = false)
    private String materialName;

    /** 规格型号，查询时回填 */
    @TableField(exist = false)
    private String specModel;

    /** 单位名称，查询时回填 */
    @TableField(exist = false)
    private String unitName;

    /** 剩余可转单数量 = apply_qty - ordered_qty，查询时回填 */
    @TableField(exist = false)
    private BigDecimal remainQty;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPrId() { return prId; }
    public void setPrId(Long prId) { this.prId = prId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public BigDecimal getApplyQty() { return applyQty; }
    public void setApplyQty(BigDecimal applyQty) { this.applyQty = applyQty; }

    public BigDecimal getOrderedQty() { return orderedQty; }
    public void setOrderedQty(BigDecimal orderedQty) { this.orderedQty = orderedQty; }

    public BigDecimal getEstimatedPrice() { return estimatedPrice; }
    public void setEstimatedPrice(BigDecimal estimatedPrice) { this.estimatedPrice = estimatedPrice; }

    public Long getSuggestSupplierId() { return suggestSupplierId; }
    public void setSuggestSupplierId(Long suggestSupplierId) { this.suggestSupplierId = suggestSupplierId; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public BigDecimal getRemainQty() { return remainQty; }
    public void setRemainQty(BigDecimal remainQty) { this.remainQty = remainQty; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("prId", getPrId())
                .append("lineNo", getLineNo())
                .append("materialId", getMaterialId())
                .append("unitId", getUnitId())
                .append("applyQty", getApplyQty())
                .append("orderedQty", getOrderedQty())
                .append("estimatedPrice", getEstimatedPrice())
                .append("suggestSupplierId", getSuggestSupplierId())
                .append("requiredDate", getRequiredDate())
                .append("lineStatus", getLineStatus())
                .append("materialCode", getMaterialCode())
                .append("materialName", getMaterialName())
                .append("specModel", getSpecModel())
                .append("unitName", getUnitName())
                .append("remainQty", getRemainQty())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
