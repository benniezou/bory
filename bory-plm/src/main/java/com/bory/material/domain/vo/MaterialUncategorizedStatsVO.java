package com.bory.material.domain.vo;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 物料分类完备度统计（Q055 / BORY-12-0128 未分类治理）
 * <p>
 * 口径：仅统计有效物料（del_flag='0'）；未分类 = material.category_id 为 0（服务层落库占位值）
 * 或 NULL（历史脏数据兜底）。hierarchyNodeCount 为已挂接层级关系的分类数，
 * 用于观察分类树建设进度。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class MaterialUncategorizedStatsVO
{
    /** 有效物料总数 */
    private long totalMaterials;

    /** 已分类物料数 */
    private long categorizedCount;

    /** 未分类物料数（category_id 为 0 或 NULL） */
    private long unclassifiedCount;

    /** 未分类占比（百分数，保留一位小数；总数为 0 时记 0） */
    private double unclassifiedPercent;

    /** 字典中启用中的分类数 */
    private long activeCategoryCount;

    /** 已配置层级关系的分类节点数（material_category 有效行） */
    private long hierarchyNodeCount;

    public long getTotalMaterials() { return totalMaterials; }
    public void setTotalMaterials(long totalMaterials) { this.totalMaterials = totalMaterials; }

    public long getCategorizedCount() { return categorizedCount; }
    public void setCategorizedCount(long categorizedCount) { this.categorizedCount = categorizedCount; }

    public long getUnclassifiedCount() { return unclassifiedCount; }
    public void setUnclassifiedCount(long unclassifiedCount) { this.unclassifiedCount = unclassifiedCount; }

    public double getUnclassifiedPercent() { return unclassifiedPercent; }
    public void setUnclassifiedPercent(double unclassifiedPercent) { this.unclassifiedPercent = unclassifiedPercent; }

    public long getActiveCategoryCount() { return activeCategoryCount; }
    public void setActiveCategoryCount(long activeCategoryCount) { this.activeCategoryCount = activeCategoryCount; }

    public long getHierarchyNodeCount() { return hierarchyNodeCount; }
    public void setHierarchyNodeCount(long hierarchyNodeCount) { this.hierarchyNodeCount = hierarchyNodeCount; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("totalMaterials", getTotalMaterials())
                .append("categorizedCount", getCategorizedCount())
                .append("unclassifiedCount", getUnclassifiedCount())
                .append("unclassifiedPercent", getUnclassifiedPercent())
                .append("activeCategoryCount", getActiveCategoryCount())
                .append("hierarchyNodeCount", getHierarchyNodeCount())
                .toString();
    }
}
