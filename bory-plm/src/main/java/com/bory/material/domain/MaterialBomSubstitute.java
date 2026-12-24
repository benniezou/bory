package com.bory.material.domain;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * BOM 替代料实体，对应数据库表 material_bom_substitute
 * <p>
 * 同一子件行下替代物料唯一（库端 uk_item_sub_mat 兜底）；同组内按 priority 升序优先替换，
 * replace_ratio 表达「1 单位原物料 = N 单位替代料」。生效/失效日期为空区间时视为长期有效。
 * 表无 del_flag 列，删除是物理删除（随子件行整行替换）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("material_bom_substitute")
public class MaterialBomSubstitute extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联BOM子件行ID，关联 material_bom_item.id */
    @NotNull(message = "BOM子件行ID不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomItemId;

    /** 替代物料ID，关联 material.id */
    @NotNull(message = "替代物料ID不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long subMaterialId;

    /** 替代组编码（同组内按优先级替换） */
    @Size(max = 16, message = "替代组编码长度不能超过16个字符")
    private String replaceGroup;

    /** 替代优先级（数字越小优先级越高） */
    @Min(value = 1, message = "替代优先级必须大于0")
    private Integer priority;

    /** 替代用量系数（1 单位原物料 = N 单位替代料） */
    @DecimalMin(value = "0.000001", message = "替代用量系数必须大于0")
    private BigDecimal replaceRatio;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date effectiveDate;

    /** 失效日期，为空表示长期有效 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date expireDate;

    /** 替代物料编码，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private String subMaterialCode;

    /** 替代物料名称，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private String subMaterialName;

    /** 替代物料规格型号，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private String subSpecModel;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBomItemId() { return bomItemId; }
    public void setBomItemId(Long bomItemId) { this.bomItemId = bomItemId; }

    public Long getSubMaterialId() { return subMaterialId; }
    public void setSubMaterialId(Long subMaterialId) { this.subMaterialId = subMaterialId; }

    public String getReplaceGroup() { return replaceGroup; }
    public void setReplaceGroup(String replaceGroup) { this.replaceGroup = replaceGroup; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public BigDecimal getReplaceRatio() { return replaceRatio; }
    public void setReplaceRatio(BigDecimal replaceRatio) { this.replaceRatio = replaceRatio; }

    public Date getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(Date effectiveDate) { this.effectiveDate = effectiveDate; }

    public Date getExpireDate() { return expireDate; }
    public void setExpireDate(Date expireDate) { this.expireDate = expireDate; }

    public String getSubMaterialCode() { return subMaterialCode; }
    public void setSubMaterialCode(String subMaterialCode) { this.subMaterialCode = subMaterialCode; }

    public String getSubMaterialName() { return subMaterialName; }
    public void setSubMaterialName(String subMaterialName) { this.subMaterialName = subMaterialName; }

    public String getSubSpecModel() { return subSpecModel; }
    public void setSubSpecModel(String subSpecModel) { this.subSpecModel = subSpecModel; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("bomItemId", getBomItemId())
                .append("subMaterialId", getSubMaterialId())
                .append("replaceGroup", getReplaceGroup())
                .append("priority", getPriority())
                .append("replaceRatio", getReplaceRatio())
                .append("effectiveDate", getEffectiveDate())
                .append("expireDate", getExpireDate())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
