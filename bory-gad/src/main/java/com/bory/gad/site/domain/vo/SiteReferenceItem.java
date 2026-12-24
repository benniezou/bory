package com.bory.gad.site.domain.vo;

/**
 * 地点引用明细（结构化业务引用，供 /site/{id}/references 展示）
 */
public class SiteReferenceItem
{
    private String module;
    private String tableName;
    private String label;
    private long count;
    private String description;

    public SiteReferenceItem()
    {
    }

    public SiteReferenceItem(String module, String tableName, String label, long count, String description)
    {
        this.module = module;
        this.tableName = tableName;
        this.label = label;
        this.count = count;
        this.description = description;
    }

    public String getModule()
    {
        return module;
    }

    public void setModule(String module)
    {
        this.module = module;
    }

    public String getTableName()
    {
        return tableName;
    }

    public void setTableName(String tableName)
    {
        this.tableName = tableName;
    }

    public String getLabel()
    {
        return label;
    }

    public void setLabel(String label)
    {
        this.label = label;
    }

    public long getCount()
    {
        return count;
    }

    public void setCount(long count)
    {
        this.count = count;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }
}
