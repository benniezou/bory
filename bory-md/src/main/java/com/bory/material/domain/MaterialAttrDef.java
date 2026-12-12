package com.bory.material.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 物料扩展属性定义实体，对应数据库表 material_attr_def
 * <p>
 * Q054 / BORY-12-0127：material_type 仅 char(2) 四值（1原材料 2半成品 3产成品 4辅料），
 * 业务扩展属性（如环保等级、表面处理、品牌等）在物料主档上无可承载模型。本表作为
 * 自定义字段的元数据注册处：一行描述一个扩展属性的编码、名称、取值类型与字典来源，
 * 取值落在 material_attr_value（一物料一属性一行，uk material_id + attr_code）。
 * attr_code 创建后不可变更，是取值表的外键锚点；删除为逻辑删除，且存量取值未清理前禁止删除。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("material_attr_def")
public class MaterialAttrDef extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 属性编码：全局唯一，字母开头，仅限字母/数字/下划线，创建后不可变更 */
    @NotBlank(message = "属性编码不能为空")
    @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}", message = "属性编码需以字母开头，仅允许字母、数字、下划线，长度不超过64")
    @Excel(name = "属性编码")
    private String attrCode;

    /** 属性名称（展示名） */
    @NotBlank(message = "属性名称不能为空")
    @Size(max = 128, message = "属性名称长度不能超过128个字符")
    @Excel(name = "属性名称")
    private String attrName;

    /** 取值类型：1文本 2数值 3日期(yyyy-MM-dd) 4字典（字典类型取 dict_type） */
    @Pattern(regexp = "[1234]", message = "取值类型只能是1（文本）、2（数值）、3（日期）或4（字典）")
    @Excel(name = "取值类型", readConverterExp = "1=文本,2=数值,3=日期,4=字典")
    private String attrType;

    /** 字典类型：attr_type=4 时必填，对应 sys_dict_type.dict_type */
    @Size(max = 100, message = "字典类型长度不能超过100个字符")
    @Excel(name = "字典类型")
    private String dictType;

    /** 状态：0启用 1停用（停用后禁止新写取值，存量保留） */
    @Pattern(regexp = "[01]", message = "状态只能是0（启用）或1（停用）")
    @Excel(name = "状态", readConverterExp = "0=启用,1=停用")
    private String status;

    /** 删除标志：0存在，2删除（库列 del_flag，取值域走全局 logic-delete-value） */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAttrCode() { return attrCode; }
    public void setAttrCode(String attrCode) { this.attrCode = attrCode; }

    public String getAttrName() { return attrName; }
    public void setAttrName(String attrName) { this.attrName = attrName; }

    public String getAttrType() { return attrType; }
    public void setAttrType(String attrType) { this.attrType = attrType; }

    public String getDictType() { return dictType; }
    public void setDictType(String dictType) { this.dictType = dictType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("attrCode", getAttrCode())
                .append("attrName", getAttrName())
                .append("attrType", getAttrType())
                .append("dictType", getDictType())
                .append("status", getStatus())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
