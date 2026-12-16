package com.bory.gad.asset.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 资产变更记录，对应数据库表 asset_change_record
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_change_record")
public class AssetChangeRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 变更单号（编码中心 ASSET_CHANGE 发号） */
    private String changeNo;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 资产编号快照 */
    private String assetCode;

    /** 资产名称快照 */
    private String assetName;

    /** 变更类型：字典 erp_asset_change_type */
    private String changeType;

    /** 变更前部门ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long beforeDeptId;

    /** 变更前部门名称快照 */
    private String beforeDeptName;

    /** 变更后部门ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long afterDeptId;

    /** 变更后部门名称快照 */
    private String afterDeptName;

    /** 变更前保管人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long beforeCustodianId;

    /** 变更前保管人姓名快照 */
    private String beforeCustodianName;

    /** 变更后保管人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long afterCustodianId;

    /** 变更后保管人姓名快照 */
    private String afterCustodianName;

    /** 变更前存放地点ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long beforeSiteId;

    /** 变更前存放地点全路径快照 */
    private String beforeSiteName;

    /** 变更后存放地点ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long afterSiteId;

    /** 变更后存放地点全路径快照 */
    private String afterSiteName;

    /** 变更原因 */
    private String changeReason;

    /** 变更前资产状态（表中无此列，仅用于台账可读性与单元测试断言，不参与落库） */
    @TableField(exist = false)
    private String beforeStatus;

    /** 变更后资产状态（表中无此列，仅用于台账可读性与单元测试断言，不参与落库） */
    @TableField(exist = false)
    private String afterStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public Long getBeforeDeptId() { return beforeDeptId; }
    public void setBeforeDeptId(Long beforeDeptId) { this.beforeDeptId = beforeDeptId; }

    public String getBeforeDeptName() { return beforeDeptName; }
    public void setBeforeDeptName(String beforeDeptName) { this.beforeDeptName = beforeDeptName; }

    public Long getAfterDeptId() { return afterDeptId; }
    public void setAfterDeptId(Long afterDeptId) { this.afterDeptId = afterDeptId; }

    public String getAfterDeptName() { return afterDeptName; }
    public void setAfterDeptName(String afterDeptName) { this.afterDeptName = afterDeptName; }

    public Long getBeforeCustodianId() { return beforeCustodianId; }
    public void setBeforeCustodianId(Long beforeCustodianId) { this.beforeCustodianId = beforeCustodianId; }

    public String getBeforeCustodianName() { return beforeCustodianName; }
    public void setBeforeCustodianName(String beforeCustodianName) { this.beforeCustodianName = beforeCustodianName; }

    public Long getAfterCustodianId() { return afterCustodianId; }
    public void setAfterCustodianId(Long afterCustodianId) { this.afterCustodianId = afterCustodianId; }

    public String getAfterCustodianName() { return afterCustodianName; }
    public void setAfterCustodianName(String afterCustodianName) { this.afterCustodianName = afterCustodianName; }

    public Long getBeforeSiteId() { return beforeSiteId; }
    public void setBeforeSiteId(Long beforeSiteId) { this.beforeSiteId = beforeSiteId; }

    public String getBeforeSiteName() { return beforeSiteName; }
    public void setBeforeSiteName(String beforeSiteName) { this.beforeSiteName = beforeSiteName; }

    public Long getAfterSiteId() { return afterSiteId; }
    public void setAfterSiteId(Long afterSiteId) { this.afterSiteId = afterSiteId; }

    public String getAfterSiteName() { return afterSiteName; }
    public void setAfterSiteName(String afterSiteName) { this.afterSiteName = afterSiteName; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getBeforeStatus() { return beforeStatus; }
    public void setBeforeStatus(String beforeStatus) { this.beforeStatus = beforeStatus; }

    public String getAfterStatus() { return afterStatus; }
    public void setAfterStatus(String afterStatus) { this.afterStatus = afterStatus; }
}
