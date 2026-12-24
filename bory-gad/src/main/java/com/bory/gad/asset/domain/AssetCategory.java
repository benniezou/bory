package com.bory.gad.asset.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 固定资产分类字典，对应数据库表 asset_category
 * <p>
 * 只负责回答「这项固定资产属于哪一类」；部门、地点、保管人、点检、维修等
 * 分别由资产归属、地点档案、设备/模具业务承担。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@TableName("asset_category")
public class AssetCategory extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 父级分类ID，根节点为空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 分类编码（全局唯一，独立于资产编号） */
    private String categoryCode;

    /** 国标分类编码（Excel「分类说明」列，企业补充细类为空） */
    private String nationalCode;

    /** 分类名称 */
    private String categoryName;

    /** 分类层级，根节点为1 */
    private Integer categoryLevel;

    /** 分类路径，存储祖先ID路径，如 /10001/10002/ */
    private String categoryPath;

    /** 是否末级分类：1是，0否 */
    private Integer isLeaf;

    /** 同级排序号 */
    private Integer sortOrder;

    /** 状态：1启用，0停用 */
    private Integer status;

    /** 分类说明 */
    private String description;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

    public String getNationalCode() { return nationalCode; }
    public void setNationalCode(String nationalCode) { this.nationalCode = nationalCode; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public Integer getCategoryLevel() { return categoryLevel; }
    public void setCategoryLevel(Integer categoryLevel) { this.categoryLevel = categoryLevel; }

    public String getCategoryPath() { return categoryPath; }
    public void setCategoryPath(String categoryPath) { this.categoryPath = categoryPath; }

    public Integer getIsLeaf() { return isLeaf; }
    public void setIsLeaf(Integer isLeaf) { this.isLeaf = isLeaf; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
