package com.bory.fms.asset.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 资产分类新增/修改入参
 * <p>
 * id 为空走新增，非空走修改。修改时 parentId 不允许变更（移动走独立接口），
 * categoryCode 传空表示不修改；已被资产引用时服务端拒绝修改编码。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategorySaveDTO
{
    /** 主键ID（空=新增，非空=修改） */
    private Long id;

    /** 父级分类ID（空=一级分类） */
    private Long parentId;

    /** 分类编码（新增必填；修改时传空表示不变） */
    @Size(max = 50, message = "分类编码长度不能超过50个字符")
    private String categoryCode;

    /** 分类名称 */
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 100, message = "分类名称长度不能超过100个字符")
    private String categoryName;

    /** 国标分类编码（可选，对应 Excel「分类说明」列） */
    @Size(max = 20, message = "国标分类编码长度不能超过20个字符")
    private String nationalCode;

    /** 同级排序号 */
    private Integer sortOrder;

    /** 状态：1启用，0停用（新增默认启用） */
    private Integer status;

    /** 分类说明 */
    @Size(max = 500, message = "分类说明长度不能超过500个字符")
    private String description;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getNationalCode() { return nationalCode; }
    public void setNationalCode(String nationalCode) { this.nationalCode = nationalCode; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
