package com.bory.outsource.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 委外订单明细行保存入参（含工序/用料/模具三层子行）。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderDetailSaveDTO
{
    /** 行ID（仅回显用，保存时忽略） */
    private Long id;

    /** 行号：前端沿用，空则按顺序生成 */
    private Integer lineNo;

    /** 委外模式：PROCESS/PRODUCT */
    @NotBlank(message = "委外模式不能为空")
    private String subcontractMode;

    /** 物料ID */
    @NotNull(message = "物料不能为空")
    private Long materialId;

    /** 工序ID（工序委外行可选） */
    private Long processId;

    /** 工序名称快照 */
    private String processName;

    /** 生产工单ID（来源建单快照） */
    private Long woId;

    /** 生产工单号（来源建单快照） */
    private String woNo;

    /** 工艺路线ID */
    private Long woRoutingId;

    /** BOM ID */
    private Long bomId;

    /** 计价数量 */
    @NotNull(message = "计价数量不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "计价数量必须大于 0")
    private BigDecimal planQty;

    /** 计价方式：PER_UNIT/PER_WEIGHT/PER_BATCH，空默认 PER_UNIT */
    private String pricingBasis;

    /** 含税单价 */
    @DecimalMin(value = "0", message = "单价不能为负")
    private BigDecimal unitPrice;

    /** 行税率，空则取订单税率 */
    private BigDecimal taxRate;

    /** 期望交付日期，空则取订单期望日期 */
    private LocalDate expectedDate;

    /** 备注 */
    private String remark;

    /** 工序行（PROCESS 行必填） */
    private List<OsOrderOperationSaveDTO> operations;

    /** 用料行（PRODUCT 行允许为空） */
    private List<OsOrderMaterialSaveDTO> materials;

    /** 模具行 */
    private List<OsOrderMoldSaveDTO> molds;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public String getSubcontractMode()
    {
        return subcontractMode;
    }

    public void setSubcontractMode(String subcontractMode)
    {
        this.subcontractMode = subcontractMode;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public Long getProcessId()
    {
        return processId;
    }

    public void setProcessId(Long processId)
    {
        this.processId = processId;
    }

    public String getProcessName()
    {
        return processName;
    }

    public void setProcessName(String processName)
    {
        this.processName = processName;
    }

    public Long getWoId()
    {
        return woId;
    }

    public void setWoId(Long woId)
    {
        this.woId = woId;
    }

    public String getWoNo()
    {
        return woNo;
    }

    public void setWoNo(String woNo)
    {
        this.woNo = woNo;
    }

    public Long getWoRoutingId()
    {
        return woRoutingId;
    }

    public void setWoRoutingId(Long woRoutingId)
    {
        this.woRoutingId = woRoutingId;
    }

    public Long getBomId()
    {
        return bomId;
    }

    public void setBomId(Long bomId)
    {
        this.bomId = bomId;
    }

    public BigDecimal getPlanQty()
    {
        return planQty;
    }

    public void setPlanQty(BigDecimal planQty)
    {
        this.planQty = planQty;
    }

    public String getPricingBasis()
    {
        return pricingBasis;
    }

    public void setPricingBasis(String pricingBasis)
    {
        this.pricingBasis = pricingBasis;
    }

    public BigDecimal getUnitPrice()
    {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice)
    {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getTaxRate()
    {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate)
    {
        this.taxRate = taxRate;
    }

    public LocalDate getExpectedDate()
    {
        return expectedDate;
    }

    public void setExpectedDate(LocalDate expectedDate)
    {
        this.expectedDate = expectedDate;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public List<OsOrderOperationSaveDTO> getOperations()
    {
        return operations;
    }

    public void setOperations(List<OsOrderOperationSaveDTO> operations)
    {
        this.operations = operations;
    }

    public List<OsOrderMaterialSaveDTO> getMaterials()
    {
        return materials;
    }

    public void setMaterials(List<OsOrderMaterialSaveDTO> materials)
    {
        this.materials = materials;
    }

    public List<OsOrderMoldSaveDTO> getMolds()
    {
        return molds;
    }

    public void setMolds(List<OsOrderMoldSaveDTO> molds)
    {
        this.molds = molds;
    }
}
