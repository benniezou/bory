package com.bory.mes.mold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 上模登记入参（design §5.1）
 * <p>
 * 此 DTO 只做基础形状约束：模具/物料/工单的存在性、状态、适用产品有效期、
 * 计数器与产量基线口径全部由 IMoldUsageService.startUsage 在事务内校验。
 * usageType 为空时按 PRODUCTION 处理。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class StartUsageDTO
{
    /** 模具ID */
    @NotNull(message = "模具不能为空")
    private Long moldId;

    /** 使用类型：PRODUCTION/TRIAL/DEBUG，空则默认 PRODUCTION */
    private String usageType;

    /** 生产物料ID（PRODUCTION 必填；TRIAL/DEBUG 可空） */
    private Long materialId;

    /** 生产BOM ID（可空） */
    private Long bomId;

    /** 生产工单ID（PRODUCTION 必填；TRIAL/DEBUG 不校验） */
    private Long productionOrderId;

    /** 工序号快照 */
    @Min(value = 0, message = "工序号不能为负")
    private Integer operationSeq;

    /** 设备编码（快照） */
    @Size(max = 64, message = "设备编码长度不能超过64")
    private String equipmentCode;

    /** 设备名称（快照） */
    @Size(max = 128, message = "设备名称长度不能超过128")
    private String equipmentName;

    /** 开始计数器读数（COUNTER 计量时必填） */
    @DecimalMin(value = "0", message = "开始计数器读数不能为负")
    private BigDecimal startCounter;

    /** 备注 */
    @Size(max = 1000, message = "备注长度不能超过1000")
    private String remark;

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getUsageType() { return usageType; }
    public void setUsageType(String usageType) { this.usageType = usageType; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long productionOrderId) { this.productionOrderId = productionOrderId; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public String getEquipmentName() { return equipmentName; }
    public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }

    public BigDecimal getStartCounter() { return startCounter; }
    public void setStartCounter(BigDecimal startCounter) { this.startCounter = startCounter; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
