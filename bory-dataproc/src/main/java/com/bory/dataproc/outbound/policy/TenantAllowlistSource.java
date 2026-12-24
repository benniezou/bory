package com.bory.dataproc.outbound.policy;

import java.util.List;

/**
 * 动态白名单来源（DB / 缓存层），由策略在 YAML 兜底之前询问。
 *
 * <p>返回空集的含义是「我这里没登记」而不是「拒绝」—— 拒绝与否由
 * {@link AllowlistTargetPolicy} 结合 YAML 兜底一起判，否则一个缓存抖动就能把
 * 已按 YAML 放行的租户判死。
 *
 * <p>实现必须自己扛住存储层异常：拿不到就返回空集，让策略回退，
 * 绝不能把异常抛到投递链路上（白名单读失败 ≠ 允许出网）。
 *
 * @author bory
 */
public interface TenantAllowlistSource
{
    List<String> patternsOf(String tenantId);
}
