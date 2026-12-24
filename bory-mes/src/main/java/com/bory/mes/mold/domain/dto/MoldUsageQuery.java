package com.bory.mes.mold.domain.dto;

/**
 * 使用记录分页查询条件（design §7.2）
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldUsageQuery
{
    /** 使用单号（模糊） */
    private String usageNo;

    /** 模具ID（精确） */
    private Long moldId;

    /** 使用类型：字典 erp_mold_usage_type（PRODUCTION/TRIAL/DEBUG） */
    private String usageType;

    /** 状态：字典 erp_mold_usage_status（USING/COMPLETED/CANCELLED） */
    private String status;

    /** 生产工单ID（精确） */
    private Long productionOrderId;

    public String getUsageNo() { return usageNo; }
    public void setUsageNo(String usageNo) { this.usageNo = usageNo; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getUsageType() { return usageType; }
    public void setUsageType(String usageType) { this.usageType = usageType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long productionOrderId) { this.productionOrderId = productionOrderId; }
}
