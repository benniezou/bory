package com.bory.eam.repair.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

/**
 * 维修完结入参
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetRepairCompleteDTO
{
    /**
     * 工单ID
     * <p>以路径 {id} 为准，请求体中的值会被覆盖，故不做必填校验（REST 契约只要求路径携带）。</p>
     */
    private Long id;

    /** 维修人姓名 */
    @Size(max = 64, message = "维修人姓名长度不能超过64个字符")
    private String repairPersonName;

    /** 人工/外包等非备件费用（空按 0）；总成本由服务端加已过账备件成本算出 */
    @DecimalMin(value = "0", message = "其他费用不能为负数")
    private BigDecimal otherCost;

    /** 处理方案 */
    @Size(max = 500, message = "处理方案长度不能超过500个字符")
    private String solutionDesc;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRepairPersonName() { return repairPersonName; }
    public void setRepairPersonName(String repairPersonName) { this.repairPersonName = repairPersonName; }

    public BigDecimal getOtherCost() { return otherCost; }
    public void setOtherCost(BigDecimal otherCost) { this.otherCost = otherCost; }

    public String getSolutionDesc() { return solutionDesc; }
    public void setSolutionDesc(String solutionDesc) { this.solutionDesc = solutionDesc; }
}
