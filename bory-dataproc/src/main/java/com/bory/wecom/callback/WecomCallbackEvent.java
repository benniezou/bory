package com.bory.wecom.callback;

/**
 * 回调业务事件：验签、防重放、AES 解密都通过之后才发布，供业务侧订阅消费。
 *
 * <p>进程内事件，{@code plainXml} 是解密后的业务明文，订阅方按需解析；
 * <b>不得把明文写进日志或异常信息</b>。事件发布不替代被动回复：
 * 需要被动回复请另行实现 {@link WecomCallbackListener} 并返回明文 XML。
 *
 * @param msgType      明文里的 MsgType（解析失败为 unknown）
 * @param event        事件类型（如 subscribe / click），非事件消息为 null
 * @param fromUserName 发送方
 * @param agentId      应用 AgentID
 * @param plainXml     解密后的完整明文
 * @param timestamp    回调 timestamp
 * @param nonce        回调 nonce
 * @author bory
 */
public record WecomCallbackEvent(String msgType, String event, String fromUserName, String agentId,
                                 String plainXml, String timestamp, String nonce)
{
}
