package com.bory.gad.site.domain.vo;

import java.util.ArrayList;
import java.util.List;

import com.bory.gad.site.domain.Site;
import com.bory.gad.site.domain.SiteUsage;

/**
 * 地点树节点 VO
 * <p>
 * 继承 Site 复用全部档案字段；children 用于 el-tree 直接消费，
 * usages 只在详情接口填充（列表/树接口保持为空数组，避免 N+1 查询）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class SiteTreeVO extends Site
{
    private static final long serialVersionUID = 1L;

    /** 用途配置（详情接口填充） */
    private List<SiteUsage> usages = new ArrayList<>();

    /** 子节点 */
    private List<SiteTreeVO> children = new ArrayList<>();

    public List<SiteUsage> getUsages()
    {
        return usages;
    }

    public void setUsages(List<SiteUsage> usages)
    {
        this.usages = usages == null ? new ArrayList<>() : usages;
    }

    public List<SiteTreeVO> getChildren()
    {
        return children;
    }

    public void setChildren(List<SiteTreeVO> children)
    {
        this.children = children == null ? new ArrayList<>() : children;
    }
}
