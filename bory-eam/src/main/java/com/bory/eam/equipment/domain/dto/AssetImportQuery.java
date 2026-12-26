package com.bory.eam.equipment.domain.dto;

/**
 * 可引入资产查询条件。
 *
 * @author bory
 */
public class AssetImportQuery
{
    /** 资产编号/名称关键字 */
    private String keyword;

    /** 固定资产分类ID（含子树） */
    private Long categoryId;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
}
