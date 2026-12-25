package com.bory.eam.mold.domain.dto;

/**
 * 模具主档分页查询条件（design §7.1：编码/名称模糊，类型/状态/所有权/预警等级精确）
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldQuery
{
    /** 模具编号（模糊） */
    private String moldCode;

    /** 模具名称（模糊） */
    private String moldName;

    /** 模具类型编码（精确） */
    private String typeCode;

    /** 状态（精确） */
    private String status;

    /** 所有权（精确） */
    private String ownershipType;

    /** 预警等级（精确） */
    private String lifeWarningLevel;

    /** 关键字（编号 OR 名称模糊） */
    private String keyword;

    public String getMoldCode() { return moldCode; }
    public void setMoldCode(String moldCode) { this.moldCode = moldCode; }

    public String getMoldName() { return moldName; }
    public void setMoldName(String moldName) { this.moldName = moldName; }

    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getOwnershipType() { return ownershipType; }
    public void setOwnershipType(String ownershipType) { this.ownershipType = ownershipType; }

    public String getLifeWarningLevel() { return lifeWarningLevel; }
    public void setLifeWarningLevel(String lifeWarningLevel) { this.lifeWarningLevel = lifeWarningLevel; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
}
