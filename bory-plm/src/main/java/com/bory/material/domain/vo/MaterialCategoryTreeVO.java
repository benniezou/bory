package com.bory.material.domain.vo;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 物料分类树节点视图（Q055 / BORY-12-0128）
 * <p>
 * value/label 与 {@link MaterialCategoryOptionVO} 口径一致（value = 字典 dict_code =
 * material.category_id），在此之上叠层级与统计：
 * directCount 为本节点直接挂接的物料数，rollupCount 含全部子孙节点，
 * 未分类物料不进树，由统计端点单独出数。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class MaterialCategoryTreeVO
{
    /** 分类节点键（sys_dict_data.dict_code，即 material.category_id） */
    private Long value;

    /** 分类名称（sys_dict_data.dict_label） */
    private String label;

    /** 分类字典值（sys_dict_data.dict_value，如 A01） */
    private String dictValue;

    /** 父节点 dict_code，根为 0 */
    private Long parentDictCode;

    /** 物化路径，形如 /0/101/205/ */
    private String nodePath;

    /** 树层级，从 1 开始 */
    private Integer nodeLevel;

    /** 是否已在本表配置层级（false = 字典有值、层级未挂接，按根节点展示） */
    private Boolean structured;

    /** 同级排序号 */
    private Integer sortOrder;

    /** 状态（0启用 1停用） */
    private String status;

    /** 直接挂接物料数（category_id = value） */
    private Long directCount;

    /** 含子孙的本节点子树物料数 */
    private Long rollupCount;

    /** 子节点列表 */
    private List<MaterialCategoryTreeVO> children = new ArrayList<>();

    public Long getValue() { return value; }
    public void setValue(Long value) { this.value = value; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getDictValue() { return dictValue; }
    public void setDictValue(String dictValue) { this.dictValue = dictValue; }

    public Long getParentDictCode() { return parentDictCode; }
    public void setParentDictCode(Long parentDictCode) { this.parentDictCode = parentDictCode; }

    public String getNodePath() { return nodePath; }
    public void setNodePath(String nodePath) { this.nodePath = nodePath; }

    public Integer getNodeLevel() { return nodeLevel; }
    public void setNodeLevel(Integer nodeLevel) { this.nodeLevel = nodeLevel; }

    public Boolean getStructured() { return structured; }
    public void setStructured(Boolean structured) { this.structured = structured; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getDirectCount() { return directCount; }
    public void setDirectCount(Long directCount) { this.directCount = directCount; }

    public Long getRollupCount() { return rollupCount; }
    public void setRollupCount(Long rollupCount) { this.rollupCount = rollupCount; }

    public List<MaterialCategoryTreeVO> getChildren() { return children; }
    public void setChildren(List<MaterialCategoryTreeVO> children) { this.children = children; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("value", getValue())
                .append("label", getLabel())
                .append("dictValue", getDictValue())
                .append("parentDictCode", getParentDictCode())
                .append("nodeLevel", getNodeLevel())
                .append("structured", getStructured())
                .append("directCount", getDirectCount())
                .append("rollupCount", getRollupCount())
                .append("children", getChildren())
                .toString();
    }
}
