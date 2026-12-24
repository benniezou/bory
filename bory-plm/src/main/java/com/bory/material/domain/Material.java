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
 * 物料主档实体，对应数据库表 material
 * <p>
 * 主键是雪花 ID（库列为普通 bigint，不自增），物料编码 material_code 由服务层
 * 向编码中心按 MATERIAL 规则取号，永久唯一且不接受前端传入。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），与全局配置口径一致，因此 @TableLogic 不另写取值。
 * 分类、单位只存 ID，主数据字典与单位表不在本模块的迁移切片内。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("material")
public class Material extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 物料编码：服务层按编码规则 MATERIAL 生成，新增时忽略入参，修改时不可变更 */
    @Excel(name = "物料编码")
    private String materialCode;

    /** 物料名称 */
    @NotBlank(message = "物料名称不能为空")
    @Size(max = 128, message = "物料名称长度不能超过128个字符")
    @Excel(name = "物料名称")
    private String materialName;

    /** 规格型号 */
    @Size(max = 255, message = "规格型号长度不能超过255个字符")
    @Excel(name = "规格型号")
    private String specModel;

    /** 物料分类ID：取字典 erp_material_category 的 dict_code，0 表示未分类 */
    @JsonSerialize(using = ToStringSerializer.class)
    @Excel(name = "物料分类ID")
    private Long categoryId;

    /** 物料属性：取字典 erp_material_type（1原材料 2半成品 3产成品 4辅料） */
    @Pattern(regexp = "[1234]", message = "物料属性只能是1（原材料）、2（半成品）、3（产成品）或4（辅料）")
    @Excel(name = "物料属性", readConverterExp = "1=原材料,2=半成品,3=产成品,4=辅料")
    private String materialType;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    @Excel(name = "基本计量单位ID")
    private Long baseUnitId;

    /** 基本计量单位名称，非数据库字段，列表/详情查询时填充 */
    @TableField(exist = false)
    private String baseUnitName;

    /** 是否启用批次管理：0否，1是（取字典 sys_yes_no） */
    @Size(max = 1, message = "批次管理标志长度不能超过1个字符")
    @Excel(name = "批次管理", readConverterExp = "0=否,1=是")
    private String isBatch;

    /** 是否启用序列号管理：0否，1是（取字典 sys_yes_no） */
    @Size(max = 1, message = "序列号管理标志长度不能超过1个字符")
    @Excel(name = "序列号管理", readConverterExp = "0=否,1=是")
    private String isSerial;

    /** 物料状态：取字典 erp_material_status（0正常 1停用 2淘汰） */
    @Pattern(regexp = "[012]", message = "物料状态只能是0（正常）、1（停用）或2（淘汰）")
    @Excel(name = "物料状态", readConverterExp = "0=正常,1=停用,2=淘汰")
    private String status;

    /**
     * 审核状态（Q056 / BORY-12-0129）：0草稿（未生效，业务选择器不可见）1已生效。
     * 仅由服务端受控流转（新增落值、关键要素变更回落、审核通过置位），前端传入一律不作数；
     * 库端默认 1，存量行全部视为已生效，行为不破坏。
     */
    @Pattern(regexp = "[01]", message = "审核状态只能是0（草稿）或1（已生效）")
    private String auditStatus;

    /** 删除标志：0存在，2删除（库列 del_flag，取值域走全局 logic-delete-value） */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getMaterialType() { return materialType; }
    public void setMaterialType(String materialType) { this.materialType = materialType; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUnitName() { return baseUnitName; }
    public void setBaseUnitName(String baseUnitName) { this.baseUnitName = baseUnitName; }

    public String getIsBatch() { return isBatch; }
    public void setIsBatch(String isBatch) { this.isBatch = isBatch; }

    public String getIsSerial() { return isSerial; }
    public void setIsSerial(String isSerial) { this.isSerial = isSerial; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("materialCode", getMaterialCode())
                .append("materialName", getMaterialName())
                .append("specModel", getSpecModel())
                .append("categoryId", getCategoryId())
                .append("materialType", getMaterialType())
                .append("baseUnitId", getBaseUnitId())
                .append("isBatch", getIsBatch())
                .append("isSerial", getIsSerial())
                .append("status", getStatus())
                .append("auditStatus", getAuditStatus())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
