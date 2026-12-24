package com.bory.dataproc.outbound.auth;

import java.util.Map;

import com.bory.dataproc.outbound.exec.SigningContext;

/**
 * 运行时鉴权策略。
 *
 * <p>为什么必须「发送瞬间注入」而不是建单时写死：异步任务可能在队列里躺几小时，期间凭据必然过期。
 * 把 token 存进任务行，重试就永远 401 —— 更糟的是这个 401 会被当成对端问题计入 attempt，
 * 一路把任务打成 DEAD_LETTER，而真实原因只是本地凭据过期。
 *
 * @author bory
 */
public interface ApiAuthStrategy
{
    /** 策略类型，与任务行 auth_type 列严格一致（大写） */
    String type();

    /**
     * 注入鉴权头。
     *
     * @param ctx 请求上下文（headers 可写，bodyBytes 只读）
     * @param auth 鉴权参数（类型 + 凭据引用）
     */
    void apply(SigningContext ctx, AuthContext auth) throws Exception;

    /**
     * 对端返回 401/403 时回调，典型实现是让本地凭据缓存失效、下一次重新获取。
     * 没有它，OA 重启或管理员重置 token 后，本机会继续用坏 token 重试到打成死信。
     */
    default void onAuthFailure(int statusCode, AuthContext auth)
    {
        // 默认无副作用
    }

    /**
     * 发送瞬间追加的查询参数（如企业微信要求的 {@code ?access_token=...}）。
     *
     * <p>在 URI 定稿与地址校验<b>之前</b>由 {@link ApiAuthRouter} 调用，因此注入的参数
     * 不可能改变目标主机。默认空映射：Header 型策略无需关心。
     * 凭据由策略自己解析，绝不进任务行与 Outbox。
     */
    default Map<String, Object> queryParams(AuthContext auth)
    {
        return Map.of();
    }

    /** 鉴权参数：类型 + 凭据引用（凭据本身由策略自己去取，不进任务行） */
    record AuthContext(String authType, String credentialKey, String tenantId)
    {
        public AuthContext(String authType, String credentialKey)
        {
            this(authType, credentialKey, null);
        }
    }
}
