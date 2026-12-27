package com.bory.pm.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 项目关联变更留痕，对应表 bus_project_link_change（project_id 下沉方案 A）。
 * <p>
 * 不继承 BaseEntity：日志只追加不修改（无 update 通道），operator_id/operator_name/
 * change_time 按业务口径落列，不复用 create_by/update_by 语义——写法照
 * {@code ProductionOrderStateLog} 惯例。biz_id 按主单 ID 留痕：uk_mo_no 含 del_flag、
 * 单号可重用，biz_no 只是快照不能当稳定键（D01-01 实测结论）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("bus_project_link_change")
public class BusProjectLinkChange
{
    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 业务域：MES_ORDER/QMS_TASK/EAM_REPAIR */
    private String bizType;

    /** 业务主单ID（留痕稳定键） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 业务单号快照 */
    private String bizNo;

    /** 变更前项目ID（pm_project.id），BIND 时为空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long oldProjectId;

    /** 变更后项目ID（pm_project.id），UNBIND 时为空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long newProjectId;

    /** 变更类型：BIND/REBIND/UNBIND */
    private String changeType;

    /** 变更原因（必填，准入矩阵 ③④ 要求） */
    private String changeReason;

    /** 操作人用户ID（系统受控路径为 0） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 操作人账号/姓名快照 */
    private String operatorName;

    /** 变更时间（服务端时间，DATETIME(3)） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime changeTime;

    /** 来源：MANUAL/SYSTEM */
    private String source;

    /** 例外授权审批单号（ON_HOLD 补关联双签等场景，一期单号字符串不带外键） */
    private String approvalNo;

    /** 扩展载荷（JSON 字符串，照 state_log extPayload 惯例） */
    private String extPayload;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public Long getBizId() { return bizId; }
    public void setBizId(Long bizId) { this.bizId = bizId; }

    public String getBizNo() { return bizNo; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }

    public Long getOldProjectId() { return oldProjectId; }
    public void setOldProjectId(Long oldProjectId) { this.oldProjectId = oldProjectId; }

    public Long getNewProjectId() { return newProjectId; }
    public void setNewProjectId(Long newProjectId) { this.newProjectId = newProjectId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }

    public LocalDateTime getChangeTime() { return changeTime; }
    public void setChangeTime(LocalDateTime changeTime) { this.changeTime = changeTime; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getApprovalNo() { return approvalNo; }
    public void setApprovalNo(String approvalNo) { this.approvalNo = approvalNo; }

    public String getExtPayload() { return extPayload; }
    public void setExtPayload(String extPayload) { this.extPayload = extPayload; }
}
