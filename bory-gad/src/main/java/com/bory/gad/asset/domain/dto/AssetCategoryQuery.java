package com.bory.gad.asset.domain.dto;

/**
 * 资产分类树查询条件
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCategoryQuery
{
    /** 关键字（分类编码 OR 分类名称模糊） */
    private String keyword;

    /** 状态：1启用，0停用；为空查全部 */
    private Integer status;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
