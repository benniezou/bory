package com.bory.wecom.config;

/**
 * 扫一扫结果回传配置（{@code bory.wecom.scan.*}）。
 *
 * <p>企业微信没有扫码结果的服务端回调，结果只在前端 JS 回调里，必须由前端主动 POST 回后台。
 * 因此这里把「不可信输入的长度上限」与「幂等去重表边界」做成显式配置，默认关闭。
 *
 * @author bory
 */
public class WecomScanProperties
{
    /** 总开关：false 时不注册扫码结果处理器 */
    private boolean enabled = false;

    /** 单条 resultStr 的 UTF-8 字节上限 */
    private int maxResultBytes = 2048;

    /** 幂等表最大条目数（有界，防止前端无限构造新 resultStr 撑爆内存） */
    private int dedupMaxEntries = 10000;

    /** 幂等窗口（秒），同一 userid + resultStr 在窗口内只消费一次 */
    private long dedupWindowSeconds = 3600;

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public int getMaxResultBytes()
    {
        return maxResultBytes;
    }

    public void setMaxResultBytes(int maxResultBytes)
    {
        this.maxResultBytes = maxResultBytes;
    }

    public int getDedupMaxEntries()
    {
        return dedupMaxEntries;
    }

    public void setDedupMaxEntries(int dedupMaxEntries)
    {
        this.dedupMaxEntries = dedupMaxEntries;
    }

    public long getDedupWindowSeconds()
    {
        return dedupWindowSeconds;
    }

    public void setDedupWindowSeconds(long dedupWindowSeconds)
    {
        this.dedupWindowSeconds = dedupWindowSeconds;
    }
}
