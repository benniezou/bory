package com.bory.gad.asset.domain.vo;

/**
 * 统一设备身份（md_equipment）按资产挂接的最小投影。
 * <p>
 * IT 档案表只存 {@code equipment_id} 外键，编号/名称/组织归属在写入时从本投影取快照，
 * 避免档案侧再复制一份设备主数据。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class ItEquipmentLinkVO
{
    private Long equipmentId;

    private Long companyId;

    private Long factoryId;

    private String plantCode;

    private String equipmentCode;

    private String equipmentName;

    public Long getEquipmentId()
    {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId)
    {
        this.equipmentId = equipmentId;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Long getFactoryId()
    {
        return factoryId;
    }

    public void setFactoryId(Long factoryId)
    {
        this.factoryId = factoryId;
    }

    public String getPlantCode()
    {
        return plantCode;
    }

    public void setPlantCode(String plantCode)
    {
        this.plantCode = plantCode;
    }

    public String getEquipmentCode()
    {
        return equipmentCode;
    }

    public void setEquipmentCode(String equipmentCode)
    {
        this.equipmentCode = equipmentCode;
    }

    public String getEquipmentName()
    {
        return equipmentName;
    }

    public void setEquipmentName(String equipmentName)
    {
        this.equipmentName = equipmentName;
    }
}
