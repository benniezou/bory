package com.bory.print.domain;

import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 打印代理注册表 print_agent
 * <p>一机一令：代理令牌由注册（或重置）时服务端随机发号，明文只在发号响应中出现一次，
 * 库内仅存 SHA-256 摘要；吊销（status=1）后立即失效。agentCode 与令牌强绑定：
 * /print/agent/** 请求携带的 agentCode 必须与令牌所属代理一致。</p>
 *
 * @author bory
 */
@TableName("print_agent")
public class PrintAgent extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 正常（可通行） */
    public static final String STATUS_NORMAL = "0";

    /** 已吊销（令牌立即失效） */
    public static final String STATUS_REVOKED = "1";

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 代理编码（与 print_printer.agent_code 对应） */
    private String agentCode;

    /** 代理名称 */
    private String agentName;

    /** 当前令牌 SHA-256 摘要（hex，永不回显） */
    @JsonIgnore
    private String tokenHash;

    /** 令牌签发时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date tokenIssueTime;

    /** 状态(0正常 1已吊销) */
    private String status;

    /** 最近活动时间（代理鉴权通过时回填） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastActiveTime;

    /** 删除标志(0有效 2已删) */
    @TableLogic
    private Integer delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getAgentCode()
    {
        return agentCode;
    }

    public void setAgentCode(String agentCode)
    {
        this.agentCode = agentCode;
    }

    public String getAgentName()
    {
        return agentName;
    }

    public void setAgentName(String agentName)
    {
        this.agentName = agentName;
    }

    public String getTokenHash()
    {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash)
    {
        this.tokenHash = tokenHash;
    }

    public Date getTokenIssueTime()
    {
        return tokenIssueTime;
    }

    public void setTokenIssueTime(Date tokenIssueTime)
    {
        this.tokenIssueTime = tokenIssueTime;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Date getLastActiveTime()
    {
        return lastActiveTime;
    }

    public void setLastActiveTime(Date lastActiveTime)
    {
        this.lastActiveTime = lastActiveTime;
    }

    public Integer getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag)
    {
        this.delFlag = delFlag;
    }
}
