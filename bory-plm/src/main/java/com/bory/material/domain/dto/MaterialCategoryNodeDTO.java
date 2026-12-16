package com.bory.material.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 物料分类层级节点维护 DTO（Q055 / BORY-12-0128）
 * <p>
 * dictCode 为字典 erp_material_category 的 dict_code（即 material.category_id）；
 * 有行即挂接层级、无行落库为一级节点，upsert 语义：不存在则新建，存在则视为移动/改排序。
 * 挂到根节点时 parentDictCode 传 0 或不传；后端拦截「挂到自身/子孙节点」「超过最大层级」「父级停用」。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class MaterialCategoryNodeDTO
{
    /** 分类节点键（sys_dict_data.dict_code，字典 erp_material_category） */
    @NotNull(message = "物料分类不能为空")
    private Long dictCode;

    /** 父分类节点 dict_code，根为 0（不传视为 0） */
    private Long parentDictCode;

    /** 同级排序号（不传默认 0） */
    private Integer sortOrder;

    /** 层级维护说明（写入 remark 审计列） */
    @Size(max = 255, message = "层级维护说明长度不能超过255个字符")
    private String reason;

    public Long getDictCode() { return dictCode; }
    public void setDictCode(Long dictCode) { this.dictCode = dictCode; }

    public Long getParentDictCode() { return parentDictCode; }
    public void setParentDictCode(Long parentDictCode) { this.parentDictCode = parentDictCode; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
