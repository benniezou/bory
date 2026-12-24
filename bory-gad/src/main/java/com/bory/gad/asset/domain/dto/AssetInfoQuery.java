package com.bory.gad.asset.domain.dto;

/**
 * 资产主档分页查询条件（design §6：编号/名称/大类/状态/部门/保管人/区域/关键字）
 * <p>
 * keyword 在资产编号与名称上做 OR 模糊匹配；其余字段精确匹配。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInfoQuery
{
    /** 资产编号（模糊） */
    private String assetCode;

    /** 资产名称（模糊） */
    private String assetName;

    /** 资产大类（精确） */
    private String assetCategory;

    /** 资产分类ID（选中非末级分类时自动包含其全部下级） */
    private Long categoryId;

    /** 资产状态（精确） */
    private String assetStatus;

    /** 设备引入状态（精确）：0-未引入 1-已引入 */
    private Integer introduceStatus;

    /** 取得方式（精确）：字典 erp_asset_source_type */
    private String acquisitionType;

    /** 使用部门ID（精确） */
    private Long deptId;

    /** 保管人ID（精确） */
    private Long custodianId;

    /** 存放地点ID（site.id，精确） */
    private Long siteId;

    /** 关键字（编号 OR 名称模糊） */
    private String keyword;

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public String getAssetCategory() { return assetCategory; }
    public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getAssetStatus() { return assetStatus; }
    public void setAssetStatus(String assetStatus) { this.assetStatus = assetStatus; }

    public Integer getIntroduceStatus() { return introduceStatus; }
    public void setIntroduceStatus(Integer introduceStatus) { this.introduceStatus = introduceStatus; }

    public String getAcquisitionType() { return acquisitionType; }
    public void setAcquisitionType(String acquisitionType) { this.acquisitionType = acquisitionType; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public Long getCustodianId() { return custodianId; }
    public void setCustodianId(Long custodianId) { this.custodianId = custodianId; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
}
