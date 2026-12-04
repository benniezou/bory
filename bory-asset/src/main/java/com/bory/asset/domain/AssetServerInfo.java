package com.bory.asset.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 服务器资产扩展，对应数据库表 asset_server_info
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_server_info")
public class AssetServerInfo extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 主机名 */
    private String hostname;

    /** 机柜编号 */
    private String cabinetNo;

    /** CPU核数 */
    private Integer cpuCores;

    /** 内存(GB) */
    private Integer memoryGb;

    /** 管理IP */
    private String manageIp;

    /** 业务IP */
    private String businessIp;

    /** 操作系统版本 */
    private String osVersion;

    /** 更新人姓名快照 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }

    public String getCabinetNo() { return cabinetNo; }
    public void setCabinetNo(String cabinetNo) { this.cabinetNo = cabinetNo; }

    public Integer getCpuCores() { return cpuCores; }
    public void setCpuCores(Integer cpuCores) { this.cpuCores = cpuCores; }

    public Integer getMemoryGb() { return memoryGb; }
    public void setMemoryGb(Integer memoryGb) { this.memoryGb = memoryGb; }

    public String getManageIp() { return manageIp; }
    public void setManageIp(String manageIp) { this.manageIp = manageIp; }

    public String getBusinessIp() { return businessIp; }
    public void setBusinessIp(String businessIp) { this.businessIp = businessIp; }

    public String getOsVersion() { return osVersion; }
    public void setOsVersion(String osVersion) { this.osVersion = osVersion; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
}
