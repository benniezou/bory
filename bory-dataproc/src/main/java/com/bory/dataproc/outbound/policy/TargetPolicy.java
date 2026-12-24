package com.bory.dataproc.outbound.policy;

/**
 * 目标策略：入口层的第一道 SSRF 防线，只回答「这个租户能不能往这个地址发这个方法」。
 *
 * @author bory
 */
public interface TargetPolicy
{
    /**
     * @param tenantId 租户标识；null/blank 一律拒绝（不允许匿名租户）
     * @param url      完整目标 URL
     * @param method   HTTP 方法
     * @return false 表示拒绝投递；抛异常仅用于配置错误，判定本身不抛
     */
    boolean isAllowed(String tenantId, String url, String method);

    /** 拒绝原因码（供回执与告警），上一次 isAllowed 的判定结果 */
    String lastRejectCode();
}
