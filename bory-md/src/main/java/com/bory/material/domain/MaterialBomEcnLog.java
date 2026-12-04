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
 * BOM 工程变更记录实体，对应数据库表 material_bom_ecn_log
 * <p>
 * 一次升版生成一条「待审」记录，发布时把差异明细写回并置为「通过」；
 * change_detail 是 JSON 文本（新增/删除/修改行 + 汇总），由前端解析成时间线展示。
 * ECN 单号由服务层生成，表无 del_flag 列，历史记录不做删除。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("material_bom_ecn_log")
public class MaterialBomEcnLog extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工程变更单号（ECN） */
    @Size(max = 64, message = "ECN单号长度不能超过64个字符")
    private String ecnNo;

    /** 成品物料ID */
    @NotNull(message = "成品料号不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentMaterialId;

    /** 变更前原BOM主表ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceBomId;

    /** 变更后新BOM主表ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long targetBomId;

    /** 变更原因摘要 */
    @Size(max = 255, message = "变更原因长度不能超过255个字符")
    private String changeReason;

    /** 变更明细对比（JSON 文本：新增/删除/修改行 + 汇总） */
    private String changeDetail;

    /** 审批状态：取字典 erp_bom_ecn_status（0待审 1通过 2驳回） */
    @Pattern(regexp = "[012]", message = "审批状态只能是0（待审）、1（通过）或2（驳回）")
    private String approveStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEcnNo() { return ecnNo; }
    public void setEcnNo(String ecnNo) { this.ecnNo = ecnNo; }

    public Long getParentMaterialId() { return parentMaterialId; }
    public void setParentMaterialId(Long parentMaterialId) { this.parentMaterialId = parentMaterialId; }

    public Long getSourceBomId() { return sourceBomId; }
    public void setSourceBomId(Long sourceBomId) { this.sourceBomId = sourceBomId; }

    public Long getTargetBomId() { return targetBomId; }
    public void setTargetBomId(Long targetBomId) { this.targetBomId = targetBomId; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getChangeDetail() { return changeDetail; }
    public void setChangeDetail(String changeDetail) { this.changeDetail = changeDetail; }

    public String getApproveStatus() { return approveStatus; }
    public void setApproveStatus(String approveStatus) { this.approveStatus = approveStatus; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("ecnNo", getEcnNo())
                .append("parentMaterialId", getParentMaterialId())
                .append("sourceBomId", getSourceBomId())
                .append("targetBomId", getTargetBomId())
                .append("changeReason", getChangeReason())
                .append("approveStatus", getApproveStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
