package com.bory.wecom.config;

import java.util.ArrayList;
import java.util.List;

/**
 * 企业微信入站回调配置（{@code bory.wecom.callback.*}）。
 *
 * <p>Token 与 EncodingAESKey 是对称密钥，与 corpsecret 同级敏感，因此<b>不</b>提供明文配置字段，
 * 一律通过 {@code CredentialResolver} 按引用键在请求瞬间解析；未配置解析器时 fail-closed。
 *
 * @author bory
 */
public class WecomCallbackProperties
{
    /** 回调总开关：默认关闭，打开后才会注册匿名回调控制器 */
    private boolean enabled = false;

    /** 回调 URL 路径（需与企微管理端填写的 URL 一致） */
    private String path = "/wecom/callback";

    /** Token 在 CredentialResolver 中的引用键 */
    private String tokenCredentialKey = "WECOM_CALLBACK_TOKEN";

    /** EncodingAESKey 在 CredentialResolver 中的引用键 */
    private String encodingAesKeyCredentialKey = "WECOM_CALLBACK_AES_KEY";

    /** 解密后校验的 receiveId；留空时取 corpId（自建应用回调语义） */
    private String receiveId = "";

    /** 无业务被动回复时的响应体；"success" 或空串，按具体回调业务文档要求设置 */
    private String defaultReply = "success";

    /** timestamp 容忍偏差（秒），防重放同时兼容时钟漂移 */
    private long timestampToleranceSeconds = 300;

    /** nonce 去重窗口（秒），官方约定两小时内不重复 */
    private int replayWindowSeconds = 7200;

    /** 进程内去重表最大条目数（有界，防内存泄漏） */
    private int maxReplayEntries = 10000;

    /** POST 请求体最大字节数，防大包打满内存 */
    private int maxBodyBytes = 65536;

    /** 可选来源 IP / CIDR 白名单；为空表示不限制（仍强制验签） */
    private List<String> ipAllowlist = new ArrayList<>();

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public String getPath()
    {
        return path;
    }

    public void setPath(String path)
    {
        this.path = path;
    }

    public String getTokenCredentialKey()
    {
        return tokenCredentialKey;
    }

    public void setTokenCredentialKey(String tokenCredentialKey)
    {
        this.tokenCredentialKey = tokenCredentialKey;
    }

    public String getEncodingAesKeyCredentialKey()
    {
        return encodingAesKeyCredentialKey;
    }

    public void setEncodingAesKeyCredentialKey(String encodingAesKeyCredentialKey)
    {
        this.encodingAesKeyCredentialKey = encodingAesKeyCredentialKey;
    }

    public String getReceiveId()
    {
        return receiveId;
    }

    public void setReceiveId(String receiveId)
    {
        this.receiveId = receiveId;
    }

    public String getDefaultReply()
    {
        return defaultReply;
    }

    public void setDefaultReply(String defaultReply)
    {
        this.defaultReply = defaultReply;
    }

    public long getTimestampToleranceSeconds()
    {
        return timestampToleranceSeconds;
    }

    public void setTimestampToleranceSeconds(long timestampToleranceSeconds)
    {
        this.timestampToleranceSeconds = timestampToleranceSeconds;
    }

    public int getReplayWindowSeconds()
    {
        return replayWindowSeconds;
    }

    public void setReplayWindowSeconds(int replayWindowSeconds)
    {
        this.replayWindowSeconds = replayWindowSeconds;
    }

    public int getMaxReplayEntries()
    {
        return maxReplayEntries;
    }

    public void setMaxReplayEntries(int maxReplayEntries)
    {
        this.maxReplayEntries = maxReplayEntries;
    }

    public int getMaxBodyBytes()
    {
        return maxBodyBytes;
    }

    public void setMaxBodyBytes(int maxBodyBytes)
    {
        this.maxBodyBytes = maxBodyBytes;
    }

    public List<String> getIpAllowlist()
    {
        return ipAllowlist;
    }

    public void setIpAllowlist(List<String> ipAllowlist)
    {
        this.ipAllowlist = ipAllowlist == null ? new ArrayList<>() : new ArrayList<>(ipAllowlist);
    }
}
