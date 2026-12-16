package com.bory.mes.production.domain;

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
 * MRP 运算批次，对应数据库表 mrp_plan_run
 * <p>
 * 批次号 MR-YYYYMM-XXXXX 由编码中心 MRP_RUN 发号。同步运算，状态只有
 * RUNNING → SUCCESS | FAILED 两跳；统计四列（mo/material/shortage/created）与
 * cost_millis 在运算结束时回写，口径同 MrpRunResultVO。
 * 失败原因写 error_message（截断 1000），批次记录由独立事务写入与收尾，
 * 引擎事务回滚不会把失败痕迹一起滚掉。批次不提供删除入口。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("mrp_plan_run")
public class MrpPlanRun extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属MRP计划ID（mrp_plan.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 批次号（MR-YYYYMM-XXXXX，编码中心 MRP_RUN 发号） */
    private String runNo;

    /** 触发方式：字典 erp_mrp_run_type（MANUAL/SCHEDULED） */
    private String runType;

    /** 运算模式：本期只有 FULL（预留增量） */
    private String runMode;

    /** 触发来源：MANUAL / SCHEDULED / MO_EVENT（工单事件联动重算） */
    private String triggerSource;

    /** 触发业务单号（联动重算时记录发起工单号，手工执行为空） */
    private String triggerBizNo;

    /** 受影响物料编码（逗号分隔，联动重算记录变更物料，全量为空） */
    private String affectedItems;

    /** 批次状态：字典 erp_mrp_run_status（RUNNING/SUCCESS/FAILED） */
    private String status;

    /** 参与运算的未结案工单数 */
    private Integer moCount;

    /** 参与运算的需求物料数 */
    private Integer materialCount;

    /** 存在净缺口的物料数 */
    private Integer shortageMaterialCount;

    /** 本次新增建议数 */
    private Integer createdCount;

    /** 本次产出的生产建议数 */
    private Integer productionSuggestionCount;

    /** 运算耗时（毫秒） */
    private Long costMillis;

    /** 失败原因（异常 message 截断 1000） */
    private String errorMessage;

    /** 开始时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /** 结束时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    /** 删除标志（0存在 2删除，批次无删除入口） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public String getRunNo() { return runNo; }
    public void setRunNo(String runNo) { this.runNo = runNo; }

    public String getRunType() { return runType; }
    public void setRunType(String runType) { this.runType = runType; }

    public String getRunMode() { return runMode; }
    public void setRunMode(String runMode) { this.runMode = runMode; }

    public String getTriggerSource() { return triggerSource; }
    public void setTriggerSource(String triggerSource) { this.triggerSource = triggerSource; }

    public String getTriggerBizNo() { return triggerBizNo; }
    public void setTriggerBizNo(String triggerBizNo) { this.triggerBizNo = triggerBizNo; }

    public String getAffectedItems() { return affectedItems; }
    public void setAffectedItems(String affectedItems) { this.affectedItems = affectedItems; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getMoCount() { return moCount; }
    public void setMoCount(Integer moCount) { this.moCount = moCount; }

    public Integer getMaterialCount() { return materialCount; }
    public void setMaterialCount(Integer materialCount) { this.materialCount = materialCount; }

    public Integer getShortageMaterialCount() { return shortageMaterialCount; }
    public void setShortageMaterialCount(Integer shortageMaterialCount) { this.shortageMaterialCount = shortageMaterialCount; }

    public Integer getCreatedCount() { return createdCount; }
    public void setCreatedCount(Integer createdCount) { this.createdCount = createdCount; }

    public Integer getProductionSuggestionCount() { return productionSuggestionCount; }
    public void setProductionSuggestionCount(Integer productionSuggestionCount) { this.productionSuggestionCount = productionSuggestionCount; }

    public Long getCostMillis() { return costMillis; }
    public void setCostMillis(Long costMillis) { this.costMillis = costMillis; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getFinishTime() { return finishTime; }
    public void setFinishTime(LocalDateTime finishTime) { this.finishTime = finishTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
