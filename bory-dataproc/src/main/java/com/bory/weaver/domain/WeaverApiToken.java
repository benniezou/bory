package com.bory.weaver.domain;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.Date;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 泛微接口令牌登记（表 weaver_api_token，源表 wv_api_token）。
 *
 * <p>公共列见 {@link WeaverBaseEntity}。活行唯一约束是
 * {@code uk_weaver_api_token_code(code, active_flag)}。</p>
 *
 * <p>{@code code} 是 {@code corp_code:app_key} 拼合的服务端派生列（来源写在列注释里），
 * 新增与修改由服务层按提交的企业标识与应用标识重算，前端提交的值一律忽略，不可手改。</p>
 *
 * <p>{@code appSecret} / {@code accessToken} 按字段字典落 VARBINARY，Java 侧是 {@code byte[]}，
 * JSON 以 Base64 字符串收发；本轮口径是「直通登记」，不加解密。
 * Q032/BORY-12-0074 起 {@code refreshToken} 由服务层 AES-256-GCM 加密落库（ENC: 前缀，
 * 双读单写过渡存量明文），查询出参掩码。</p>
 *
 * <p>本轮不做任何对接与刷新：{@code refreshThreshold} / {@code lastRefreshAt} /
 * {@code refreshCount} / {@code errorMsg} 只作登记与展示，服务层不写刷新逻辑。</p>
 *
 * @author bory
 */
public class WeaverApiToken extends WeaverBaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 租户唯一标识（corp_code:app_key 拼合，服务端派生，不可手改） */
    private String code;

    @NotBlank(message = "企业名称不能为空")
    /** 企业名称 */
    private String name;

    @NotBlank(message = "企业唯一标识不能为空")
    /** 企业唯一标识（泛微OA侧快照，不关联本系统任何表） */
    private String corpCode;

    @NotBlank(message = "企业OA地址不能为空")
    /** 企业OA地址（带端口的完整 host） */
    private String corpUrl;

    @NotBlank(message = "应用标识不能为空")
    /** 应用标识（泛微OA侧快照） */
    private String appKey;

    /** AppSecret 密文（字典口径直通，VARBINARY(512) → byte[]，JSON 走 Base64） */
    private byte[] appSecret;

    /** accessToken 密文（直通，VARBINARY(1024) → byte[]，JSON 走 Base64） */
    private byte[] accessToken;

    /** refreshToken（服务层 AES-256-GCM 密文落库，出参掩码；Q032/BORY-12-0074） */
    private String refreshToken;

    @NotBlank(message = "授权类型不能为空")
    /** 授权类型（dict:WEAVER_GRANT_TYPE，取值清单字典未给） */
    private String grantType;

    /** 绝对过期时间 datetime(3) */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expiresTime;

    /** 建议刷新阈值 datetime(3)：本轮不做刷新，仅登记展示 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date refreshThreshold;

    /** 最近成功刷新时间 datetime(3) */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastRefreshAt;

    @Min(value = 0, message = "累计刷新次数不能为负数")
    /** 累计刷新次数（字典 int unsigned 先例，本轮按硬约束建 INT） */
    private Integer refreshCount;

    /** 最近一次失败原因 */
    private String errorMsg;

    @Pattern(regexp = "\\s*(0|1|2)?\\s*", message = "令牌状态取值必须是 012")
    /** 状态：0有效 1禁用 2异常（dict:WEAVER_TOKEN_STATUS，CHAR(1) 按字典原样建） */
    private String status;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCorpCode() { return corpCode; }
    public void setCorpCode(String corpCode) { this.corpCode = corpCode; }

    public String getCorpUrl() { return corpUrl; }
    public void setCorpUrl(String corpUrl) { this.corpUrl = corpUrl; }

    public String getAppKey() { return appKey; }
    public void setAppKey(String appKey) { this.appKey = appKey; }

    public byte[] getAppSecret() { return appSecret; }
    public void setAppSecret(byte[] appSecret) { this.appSecret = appSecret; }

    public byte[] getAccessToken() { return accessToken; }
    public void setAccessToken(byte[] accessToken) { this.accessToken = accessToken; }

    public String getRefreshToken() { return refreshToken; }
    public void setRefreshToken(String refreshToken) { this.refreshToken = refreshToken; }

    public String getGrantType() { return grantType; }
    public void setGrantType(String grantType) { this.grantType = grantType; }

    public Date getExpiresTime() { return expiresTime; }
    public void setExpiresTime(Date expiresTime) { this.expiresTime = expiresTime; }

    public Date getRefreshThreshold() { return refreshThreshold; }
    public void setRefreshThreshold(Date refreshThreshold) { this.refreshThreshold = refreshThreshold; }

    public Date getLastRefreshAt() { return lastRefreshAt; }
    public void setLastRefreshAt(Date lastRefreshAt) { this.lastRefreshAt = lastRefreshAt; }

    public Integer getRefreshCount() { return refreshCount; }
    public void setRefreshCount(Integer refreshCount) { this.refreshCount = refreshCount; }

    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
