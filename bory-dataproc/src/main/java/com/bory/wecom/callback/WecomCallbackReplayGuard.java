package com.bory.wecom.callback;

import java.time.Duration;

import com.bory.dataproc.outbound.support.BoundedTtlCache;

/**
 * 回调重放防护：校验 timestamp 时间窗 + 对 (timestamp, nonce) 做有界 TTL 去重。
 *
 * <p>官方约定 nonce 两小时内不重复，timestamp 与 nonce 联合防重放；
 * 去重键刻意<b>不含密文</b>，否则同一 nonce 换个密文即可绕过。
 * 本防护只做<b>进程内</b>去重，多实例部署时可配合入口网关/Redis 做全局去重。
 *
 * <p>注意：必须在验签通过<b>之后</b>调用，否则攻击者可用任意 nonce 撑爆去重表。
 *
 * @author bory
 */
public final class WecomCallbackReplayGuard
{
    private final long toleranceSeconds;
    private final BoundedTtlCache<String, Boolean> seen;

    public WecomCallbackReplayGuard(long toleranceSeconds, int maxEntries, Duration replayWindow)
    {
        this.toleranceSeconds = Math.max(1L, toleranceSeconds);
        this.seen = new BoundedTtlCache<>(maxEntries,
                replayWindow == null || replayWindow.isNegative() || replayWindow.isZero()
                        ? Duration.ofHours(2) : replayWindow);
    }

    /** 时间窗与去重校验；返回 true 表示首次通过，重复或过期由 {@link WecomCallbackException} 拒绝。 */
    public boolean checkAndRecord(String timestamp, String nonce)
    {
        long ts;
        try
        {
            ts = Long.parseLong(timestamp);
        }
        catch (NumberFormatException e)
        {
            throw new WecomCallbackException("BAD_TIMESTAMP", "回调 timestamp 非法");
        }
        long now = System.currentTimeMillis() / 1000L;
        if (Math.abs(now - ts) > toleranceSeconds)
        {
            throw new WecomCallbackException("STALE_TIMESTAMP", "回调 timestamp 超出允许时间窗");
        }
        String key = ts + ":" + nonce;
        if (!seen.putIfAbsent(key, Boolean.TRUE))
        {
            throw new WecomCallbackException("REPLAY_DETECTED", "重复的回调请求");
        }
        return true;
    }

    public int size()
    {
        return seen.size();
    }
}
