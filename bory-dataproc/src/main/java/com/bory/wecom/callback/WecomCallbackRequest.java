package com.bory.wecom.callback;

/**
 * 从 HTTP 层剥离出的回调入参（与 Servlet API 解耦，便于单测与复用）。
 *
 * @param msgSignature URL 参数 msg_signature（已 URL decode）
 * @param timestamp    URL 参数 timestamp
 * @param nonce        URL 参数 nonce
 * @param echostr      GET 验证 URL 的 echostr（已 URL decode）；POST 时为 null
 * @param body         POST 原始请求体（UTF-8）；GET 时为 null
 * @param remoteAddr   直连来源 IP，可为 null
 * @author bory
 */
public record WecomCallbackRequest(String msgSignature, String timestamp, String nonce,
                                   String echostr, String body, String remoteAddr)
{
}
