package com.bory.wecom.config;

import java.time.Duration;

/**
 * 企业微信 access_token 缓存端口。
 *
 * <p>只存 token 字符串与 TTL，不存 corpsecret；条件失效用于避免并发刷新竞态误删新 token。
 *
 * @author bory
 */
public interface WecomTokenCache
{
    String get(String key);

    void put(String key, String token, Duration ttl);

    /** 仅当缓存中的 token 与失败请求所用 token 一致时删除，返回是否删除 */
    boolean invalidateIfMatch(String key, String usedToken);
}
