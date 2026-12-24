package com.bory.material.domain;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * BOM 主表实体，对应数据库表 material_bom
 * <p>
 * 同一成品物料 + BOM 类型 + 版本号唯一（库端 uk_mat_type_ver 兜底）。
 * 发布是「切换默认版本」：同一成品同类型下只允许一个 is_default = 1 且 bom_status = 2 的版本，
 * 切换与归档由生命周期服务在成品物料行锁内串行完成。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），仅草稿状态允许删除。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("material_bom")
public class MaterialBom extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** BOM 单号：服务层按编码规则 BOM 生成 */
    @Size(max = 64, message = "BOM单号长度不能超过64个字符")
    private String bomNo;

    /** 成品物料ID，关联 material.id */
    @NotNull(message = "成品料号不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentMaterialId;

    /** BOM类型：取字典 erp_bom_type（1制造BOM 2工程BOM 3成本BOM） */
    @Pattern(regexp = "[123]", message = "BOM类型只能是1（制造BOM）、2（工程BOM）或3（成本BOM）")
    private String bomType;

    /** 版本号，如 V1.0、V1.1 */
    @Size(max = 32, message = "版本号长度不能超过32个字符")
    private String bomVersion;

    /** 基准产出数量（通常为 1） */
    private BigDecimal baseQty;

    /** 是否当前默认生效版本：0否，1是 */
    @Pattern(regexp = "[01]", message = "默认版本标志只能是0（否）或1（是）")
    private String isDefault;

    /** BOM状态：取字典 erp_bom_status（0草稿 1审核中 2已发布 3已归档） */
    @Pattern(regexp = "[0123]", message = "BOM状态只能是0（草稿）、1（审核中）、2（已发布）或3（已归档）")
    private String bomStatus;

    /** 发布生效时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date effectiveTime;

    /** 删除标志：0存在，2删除（库列 del_flag，取值域走全局 logic-delete-value） */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    /** 子件明细，非数据库字段，详情查询时填充 */
    @TableField(exist = false)
    private List<MaterialBomItem> items;

    /** 成品料号，非数据库字段，列表/详情查询时填充 */
    @TableField(exist = false)
    private String parentMaterialCode;

    /** 成品名称，非数据库字段，列表/详情查询时填充 */
    @TableField(exist = false)
    private String parentMaterialName;

    /** 成品规格型号，非数据库字段，列表/详情查询时填充 */
    @TableField(exist = false)
    private String parentSpecModel;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBomNo() { return bomNo; }
    public void setBomNo(String bomNo) { this.bomNo = bomNo; }

    public Long getParentMaterialId() { return parentMaterialId; }
    public void setParentMaterialId(Long parentMaterialId) { this.parentMaterialId = parentMaterialId; }

    public String getBomType() { return bomType; }
    public void setBomType(String bomType) { this.bomType = bomType; }

    public String getBomVersion() { return bomVersion; }
    public void setBomVersion(String bomVersion) { this.bomVersion = bomVersion; }

    public BigDecimal getBaseQty() { return baseQty; }
    public void setBaseQty(BigDecimal baseQty) { this.baseQty = baseQty; }

    public String getIsDefault() { return isDefault; }
    public void setIsDefault(String isDefault) { this.isDefault = isDefault; }

    public String getBomStatus() { return bomStatus; }
    public void setBomStatus(String bomStatus) { this.bomStatus = bomStatus; }

    public Date getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(Date effectiveTime) { this.effectiveTime = effectiveTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<MaterialBomItem> getItems() { return items; }
    public void setItems(List<MaterialBomItem> items) { this.items = items; }

    public String getParentMaterialCode() { return parentMaterialCode; }
    public void setParentMaterialCode(String parentMaterialCode) { this.parentMaterialCode = parentMaterialCode; }

    public String getParentMaterialName() { return parentMaterialName; }
    public void setParentMaterialName(String parentMaterialName) { this.parentMaterialName = parentMaterialName; }

    public String getParentSpecModel() { return parentSpecModel; }
    public void setParentSpecModel(String parentSpecModel) { this.parentSpecModel = parentSpecModel; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("bomNo", getBomNo())
                .append("parentMaterialId", getParentMaterialId())
                .append("bomType", getBomType())
                .append("bomVersion", getBomVersion())
                .append("baseQty", getBaseQty())
                .append("isDefault", getIsDefault())
                .append("bomStatus", getBomStatus())
                .append("effectiveTime", getEffectiveTime())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
