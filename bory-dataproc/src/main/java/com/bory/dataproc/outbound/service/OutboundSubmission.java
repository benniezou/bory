package com.bory.dataproc.outbound.service;

import java.time.Duration;
import java.util.Map;

import com.bory.dataproc.outbound.domain.OutboundRequest;

/**
 * 投递入参（P-05 补齐件：参考实现里业务方直接 new DynamicApiRequest 传门面，落库字段全靠门面猜）。
 *
 * <p>与 {@link OutboundRequest} 的区别：这里是「投递意图」，带租户与业务链路字段；
 * {@link OutboundRequest} 是「执行参数」，只描述一次 HTTP 调用。二者分开是因为
 * 租户与幂等键在执行阶段毫无用处，却必须落库 —— 混在一起就会有人把 tenantId 传成 null。
 *
 * @param tenantId       租户（配额与白名单的唯一依据，必填）
 * @param bizType        业务类型（WORKFLOW/MESSAGING/REPORT/INTEGRATION…）
 * @param bizTraceId     业务单据号，排障串联用
 * @param idempotencyKey 幂等键（单据号+动作），命中返回原任务而不是重复打对端
 * @param request        执行参数
 * @param maxAttempts    最大尝试次数；null 用配置默认
 * @author bory
 */
public record OutboundSubmission(String tenantId, String bizType, String bizTraceId, String idempotencyKey,
                                 OutboundRequest request, Integer maxAttempts)
{
    public OutboundSubmission
    {
        if (request == null)
        {
            throw new IllegalArgumentException("request 不能为空");
        }
        bizType = bizType == null || bizType.isBlank() ? "WEBHOOK" : bizType.trim().toUpperCase();
    }

    /** 便捷入口：只给必填项 */
    public static OutboundSubmission of(String tenantId, String url, Object body)
    {
        return new OutboundSubmission(tenantId, "WEBHOOK", null, null,
                new OutboundRequest(url, "POST", Map.of(), Map.of(), body, Duration.ofSeconds(10), null, null),
                null);
    }
}
