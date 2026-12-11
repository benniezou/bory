package com.bory.outsource.domain.dto;

/**
 * 委外订单模具行保存入参。资产编码/名称由服务端回填，累计模次与外协状态由流转服务维护。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderMoldSaveDTO
{
    /** 模具资产ID */
    private Long assetId;

    /** 模具归属：COMPANY/SUPPLIER，空默认 COMPANY */
    private String moldOwner;

    /** 型腔数，最小 1 */
    private Integer cavityCount;

    /** 寿命模次，0 表示不预警 */
    private Integer lifeShots;

    /** 备注 */
    private String remark;

    public Long getAssetId()
    {
        return assetId;
    }

    public void setAssetId(Long assetId)
    {
        this.assetId = assetId;
    }

    public String getMoldOwner()
    {
        return moldOwner;
    }

    public void setMoldOwner(String moldOwner)
    {
        this.moldOwner = moldOwner;
    }

    public Integer getCavityCount()
    {
        return cavityCount;
    }

    public void setCavityCount(Integer cavityCount)
    {
        this.cavityCount = cavityCount;
    }

    public Integer getLifeShots()
    {
        return lifeShots;
    }

    public void setLifeShots(Integer lifeShots)
    {
        this.lifeShots = lifeShots;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
