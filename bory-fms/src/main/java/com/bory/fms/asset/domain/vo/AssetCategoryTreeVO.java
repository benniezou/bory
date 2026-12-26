package com.bory.fms.asset.domain.vo;

import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 资产分类树节点
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryTreeVO
{
    /** 分类ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 父级分类ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 分类编码 */
    private String categoryCode;

    /** 国标分类编码（企业补充细类为空） */
    private String nationalCode;

    /** 分类名称 */
    private String categoryName;

    /** 分类层级 */
    private Integer categoryLevel;

    /** 分类路径 */
    private String categoryPath;

    /** 是否末级分类：1是，0否 */
    private Integer isLeaf;

    /** 同级排序号 */
    private Integer sortOrder;

    /** 状态：1启用，0停用 */
    private Integer status;

    /** 分类说明 */
    private String description;

    /** 备注 */
    private String remark;

    /** 是否禁止在树选择器中选中（非末级节点为 true） */
    private Boolean disabled;

    /** 子分类 */
    private List<AssetCategoryTreeVO> children = new ArrayList<>();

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

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Boolean getDisabled() { return disabled; }
    public void setDisabled(Boolean disabled) { this.disabled = disabled; }

    public List<AssetCategoryTreeVO> getChildren() { return children; }
    public void setChildren(List<AssetCategoryTreeVO> children) { this.children = children; }
}
