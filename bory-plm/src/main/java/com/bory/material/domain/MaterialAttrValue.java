package com.bory.material.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 物料扩展属性取值实体，对应数据库表 material_attr_value
 * <p>
 * 一物料一属性一行（uk_mat_attr：material_id + attr_code），attr_code 锚定
 * material_attr_def 定义的取值类型与字典域，合法性由服务层写入守卫校验
 * （Q054 / BORY-12-0127，主数据扩展属性承载模型）。删除为逻辑删除；
 * 物料删除时取值随图纸同样的附属资料口径一并逻辑删除。
 * attrName/attrType/dictType 为查询装配用的非数据库字段。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("material_attr_value")
public class MaterialAttrValue extends BaseEntity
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

    /** 属性编码（material_attr_def.attr_code），创建后不可变更 */
    @NotBlank(message = "属性编码不能为空")
    @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}", message = "属性编码需以字母开头，仅允许字母、数字、下划线，长度不超过64")
    private String attrCode;

    /** 属性值：按定义的取值类型校验（文本/数值/日期 yyyy-MM-dd/字典值），清空表示删除取值 */
    @Size(max = 512, message = "属性值长度不能超过512个字符")
    private String attrValue;

    /** 删除标志：0存在，2删除（库列 del_flag，取值域走全局 logic-delete-value） */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    /** 属性名称，非数据库字段，取值列表查询时按定义装配 */
    @TableField(exist = false)
    private String attrName;

    /** 取值类型，非数据库字段，取值列表查询时按定义装配 */
    @TableField(exist = false)
    private String attrType;

    /** 字典类型，非数据库字段，取值列表查询时按定义装配 */
    @TableField(exist = false)
    private String dictType;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getAttrCode() { return attrCode; }
    public void setAttrCode(String attrCode) { this.attrCode = attrCode; }

    public String getAttrValue() { return attrValue; }
    public void setAttrValue(String attrValue) { this.attrValue = attrValue; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getAttrName() { return attrName; }
    public void setAttrName(String attrName) { this.attrName = attrName; }

    public String getAttrType() { return attrType; }
    public void setAttrType(String attrType) { this.attrType = attrType; }

    public String getDictType() { return dictType; }
    public void setDictType(String dictType) { this.dictType = dictType; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("materialId", getMaterialId())
                .append("attrCode", getAttrCode())
                .append("attrValue", getAttrValue())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
