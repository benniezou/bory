package com.bory.dataproc.outbound.exec;

import com.bory.dataproc.outbound.domain.OutboundResult;

/**
 * 业务层响应结局分类器。
 *
 * <p>部分平台（如企业微信）无论成败都返回 HTTP 200，真实成败在 JSON 体的 {@code errcode} 里。
 * 分类器在 {@code ApiOutboundFacade.runClaimed} 中于 {@code notifyFailure} / {@code dispatch}
 * 之前执行，把这类响应修正为可重试或永久失败的 {@link OutboundResult}，从而复用外呼网关
 * 既有的租约、退避、尝试历史与死信告警闭环。
 *
 * <p>返回 {@code null} 表示不插手；多个分类器按注入顺序取第一个非 null 结果。
 *
 * @author bory
 */
@FunctionalInterface
public interface OutcomeClassifier
{
    OutboundResult classify(OutboundResult raw, String authType, String url);
}
