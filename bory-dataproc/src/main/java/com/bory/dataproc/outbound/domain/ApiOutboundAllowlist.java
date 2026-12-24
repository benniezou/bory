package com.bory.dataproc.outbound.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;

/**
 * 租户出网域名白名单 api_outbound_allowlist（动态层）。
 * <p>判定口径：本表里该租户存在启用行时以本表为准，一条都没有才回退
 * {@code bory.outbound.policy.tenant-allowlist}；两边都空照样拒。
 * <p>没有 del_flag：唯一索引 (tenant_id, host_pattern) 必须绝对成立，
 * 收紧一条模式改 status，不要留软删行占着唯一键。
 *
 * @author bory
 */
@TableName("api_outbound_allowlist")
public class ApiOutboundAllowlist extends BaseEntity
{
    /** 启用态（与 sys 系的 status 口径一致：0 正常、1 停用） */
    public static final String STATUS_ENABLED = "0";

    public static final String STATUS_DISABLED = "1";

    @TableId(value = "allowlist_id", type = IdType.ASSIGN_ID)
    private Long allowlistId;

    /** 租户，与 api_outbound_task.tenant_id 同口径 */
    @Excel(name = "租户")
    private String tenantId;

    /** 精确 host 或 *.example.com（只匹配子域） */
    @Excel(name = "域名模式")
    private String hostPattern;

    /** 0=启用 1=停用 */
    @Excel(name = "状态", readConverterExp = "0=启用,1=停用")
    private String status = STATUS_ENABLED;

    public Long getAllowlistId()
    {
        return allowlistId;
    }

    public void setAllowlistId(Long allowlistId)
    {
        this.allowlistId = allowlistId;
    }

    public String getTenantId()
    {
        return tenantId;
    }

    public void setTenantId(String tenantId)
    {
        this.tenantId = tenantId;
    }

    public String getHostPattern()
    {
        return hostPattern;
    }

    public void setHostPattern(String hostPattern)
    {
        this.hostPattern = hostPattern;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }
}
