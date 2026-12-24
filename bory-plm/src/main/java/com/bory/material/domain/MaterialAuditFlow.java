package com.bory.material.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 物料主档审核流水实体，对应数据库表 material_audit_flow
 * <p>
 * Q056 / BORY-12-0129：物料新增/变更受控状态机（草稿→生效）的操作留痕。
 * 一条记录对应一次审核流转动作：1 新增落草稿（开关启用）、2 审核通过（草稿→生效）、
 * 3 关键要素变更回落（生效→草稿）。action_type/flow_status 快照记录流转前后状态，
 * 只增不改的审计链，表无 del_flag 列，历史记录不做删除（口径对齐 material_bom_ecn_log）。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
@TableName("material_audit_flow")
public class MaterialAuditFlow extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联物料主表ID（material.id） */
    @NotNull(message = "物料ID不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 动作类型：1新增落草稿 2审核通过 3关键要素变更回落 */
    @Pattern(regexp = "[123]", message = "动作类型只能是1（新增落草稿）、2（审核通过）或3（关键要素变更回落）")
    private String actionType;

    /** 流转前审核状态（0草稿 1已生效） */
    @Pattern(regexp = "[01]", message = "流转前审核状态只能是0（草稿）或1（已生效）")
    private String fromStatus;

    /** 流转后审核状态（0草稿 1已生效） */
    @Pattern(regexp = "[01]", message = "流转后审核状态只能是0（草稿）或1（已生效）")
    private String toStatus;

    /** 审核意见/回落原因摘要 */
    @Size(max = 255, message = "审核意见长度不能超过255个字符")
    private String opinion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }

    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }

    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }

    public String getOpinion() { return opinion; }
    public void setOpinion(String opinion) { this.opinion = opinion; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("materialId", getMaterialId())
                .append("actionType", getActionType())
                .append("fromStatus", getFromStatus())
                .append("toStatus", getToStatus())
                .append("opinion", getOpinion())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .toString();
    }
}
