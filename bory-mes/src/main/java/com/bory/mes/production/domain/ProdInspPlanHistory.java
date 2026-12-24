package com.bory.mes.production.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 巡检计划变更历史快照，对应数据库表 prod_insp_plan_history
 * <p>
 * 新建、编辑规则、启用、停用各追加一版完整配置 JSON 快照；
 * 只追加不修改（无 del_flag），用于回溯「当时的排程规则长什么样」。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("prod_insp_plan_history")
public class ProdInspPlanHistory extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联计划ID（prod_insp_plan.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 变更版本号（同计划内自增） */
    private Integer versionNo;

    /** 变更动作：CREATE/UPDATE/ENABLE/DISABLE */
    private String changeType;

    /** 变更后计划完整配置快照 JSON */
    private String snapshotJson;

    /** 操作人 */
    private String operatorBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getSnapshotJson() { return snapshotJson; }
    public void setSnapshotJson(String snapshotJson) { this.snapshotJson = snapshotJson; }

    public String getOperatorBy() { return operatorBy; }
    public void setOperatorBy(String operatorBy) { this.operatorBy = operatorBy; }
}
