package com.bory.eam.mold.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 模具生产使用记录（design §4.2.4）
 * <p>
 * 生成列 active_mold_id（if(status='USING', mold_id, null)）不映射到实体，
 * insert 写入会报错；「同一模具仅一条 USING」由 uk_mold_active 在库端兜底，
 * 应用层由 IMoldUsageService.startUsage 先锁后判。status/寿命结算列只能由
 * 使用链路维护。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold_usage")
public class MoldUsage extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 使用单号（编码中心 MOLD_USAGE） */
    private String usageNo;

    /** 使用类型：PRODUCTION/TRIAL/DEBUG */
    private String usageType;

    /** 模具ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** 生产物料ID（TRIAL/DEBUG 可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 生产BOM ID（可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomId;

    /** 生产工单ID（试模可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 工序号快照 */
    private Integer operationSeq;

    /** 设备编码（快照） */
    private String equipmentCode;

    /** 设备名称（快照） */
    private String equipmentName;

    /** 操作人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 操作人姓名快照 */
    private String operatorName;

    /** 本次计量方式：COUNTER/OUTPUT_QTY */
    private String lifeMethod;

    /** 上模时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /** 下模时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /** 开始计数器读数（COUNTER 必填） */
    private BigDecimal startCounter;

    /** 结束计数器读数（COUNTER 下模必填） */
    private BigDecimal endCounter;

    /** 上模时工单累计报工（合格+报废），下模计算自动产量用 */
    private BigDecimal startBaselineQty;

    /** 下模时系统自动产量（基线差） */
    private BigDecimal autoOutputQty;

    /** 车间确认产量（寿命以此为准） */
    private BigDecimal outputQty;

    /** 确认值≠自动值时必填的原因 */
    private String adjustReason;

    /** 合格数量快照 */
    private BigDecimal qualifiedQty;

    /** 不良数量快照 */
    private BigDecimal scrapQty;

    /** 实际循环/冲次 */
    private BigDecimal actualCycles;

    /** 本次寿命消耗量 */
    private BigDecimal lifeConsumption;

    /** 状态：USING/COMPLETED/CANCELLED */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsageNo() { return usageNo; }
    public void setUsageNo(String usageNo) { this.usageNo = usageNo; }

    public String getUsageType() { return usageType; }
    public void setUsageType(String usageType) { this.usageType = usageType; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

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

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }

    public String getLifeMethod() { return lifeMethod; }
    public void setLifeMethod(String lifeMethod) { this.lifeMethod = lifeMethod; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

    public BigDecimal getStartCounter() { return startCounter; }
    public void setStartCounter(BigDecimal startCounter) { this.startCounter = startCounter; }

    public BigDecimal getEndCounter() { return endCounter; }
    public void setEndCounter(BigDecimal endCounter) { this.endCounter = endCounter; }

    public BigDecimal getStartBaselineQty() { return startBaselineQty; }
    public void setStartBaselineQty(BigDecimal startBaselineQty) { this.startBaselineQty = startBaselineQty; }

    public BigDecimal getAutoOutputQty() { return autoOutputQty; }
    public void setAutoOutputQty(BigDecimal autoOutputQty) { this.autoOutputQty = autoOutputQty; }

    public BigDecimal getOutputQty() { return outputQty; }
    public void setOutputQty(BigDecimal outputQty) { this.outputQty = outputQty; }

    public String getAdjustReason() { return adjustReason; }
    public void setAdjustReason(String adjustReason) { this.adjustReason = adjustReason; }

    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }

    public BigDecimal getScrapQty() { return scrapQty; }
    public void setScrapQty(BigDecimal scrapQty) { this.scrapQty = scrapQty; }

    public BigDecimal getActualCycles() { return actualCycles; }
    public void setActualCycles(BigDecimal actualCycles) { this.actualCycles = actualCycles; }

    public BigDecimal getLifeConsumption() { return lifeConsumption; }
    public void setLifeConsumption(BigDecimal lifeConsumption) { this.lifeConsumption = lifeConsumption; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
