package com.bory.exchange.domain;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 汇率 API 数据源配置，对应数据库表 md_exchange_rate_provider。
 * <p>
 * requestConfig / responseConfig 以 JSON 字符串保存（请求参数名、响应字段映射），
 * 便于后续接入新的数据源而不改代码；密钥只保存 credentialRef 引用，
 * 认证信息应从环境变量或部署密钥系统读取，不落明文。
 * </p>
 *
 * @author bory
 */
@TableName("md_exchange_rate_provider")
public class MdExchangeRateProvider
{
    /** 主键ID（雪花） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 数据源编码 */
    private String providerCode;

    /** 数据源名称 */
    private String providerName;

    /** API 基础地址 */
    private String apiBaseUrl;

    /** 接口路径 */
    private String apiPath;

    /** API 基准币种 */
    private String apiBaseCurrency;

    /** 认证类型：NONE / API_KEY / OAUTH 等 */
    private String authType;

    /** 密钥配置引用（环境变量或密钥系统 key，不存明文） */
    private String credentialRef;

    /** 请求参数配置 JSON */
    private String requestConfig;

    /** 响应字段映射 JSON */
    private String responseConfig;

    /** 优先级（越小越优先） */
    private Integer priority;

    /** 超时秒数 */
    private Integer timeoutSeconds;

    /** 启用状态：1 启用 / 0 停用 */
    private Integer enabled;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date createTime;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }

    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }

    public String getApiBaseUrl() { return apiBaseUrl; }
    public void setApiBaseUrl(String apiBaseUrl) { this.apiBaseUrl = apiBaseUrl; }

    public String getApiPath() { return apiPath; }
    public void setApiPath(String apiPath) { this.apiPath = apiPath; }

    public String getApiBaseCurrency() { return apiBaseCurrency; }
    public void setApiBaseCurrency(String apiBaseCurrency) { this.apiBaseCurrency = apiBaseCurrency; }

    public String getAuthType() { return authType; }
    public void setAuthType(String authType) { this.authType = authType; }

    public String getCredentialRef() { return credentialRef; }
    public void setCredentialRef(String credentialRef) { this.credentialRef = credentialRef; }

    public String getRequestConfig() { return requestConfig; }
    public void setRequestConfig(String requestConfig) { this.requestConfig = requestConfig; }

    public String getResponseConfig() { return responseConfig; }
    public void setResponseConfig(String responseConfig) { this.responseConfig = responseConfig; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public Integer getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(Integer timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }

    public Date getUpdateTime() { return updateTime; }
    public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
}
