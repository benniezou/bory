package com.bory.wecom.callback;

/**
 * 企业微信回调消息消费 SPI。
 *
 * <p>由业务侧实现 bean，在验签、防重放、解密均通过后才被调用，入参是解密后的明文 XML。
 * 多个实现按 Spring 顺序执行，第一个返回非空被动回复 XML 的实现决定响应内容；
 * 全部返回 null 时按 {@code bory.wecom.callback.default-reply} 响应。
 *
 * <p>监听器不得抛出未捕获异常到 HTTP 层；如需异步处理，请自行提交到业务线程池，
 * 保证在企微回调超时（1~5 秒）前返回。
 *
 * @author bory
 */
public interface WecomCallbackListener
{
    /**
     * @param plainXml  解密后的明文消息（通常为 XML）
     * @param timestamp 回调 timestamp
     * @param nonce      回调 nonce
     * @return 被动回复明文 XML；null 表示不被动回复
     */
    String onMessage(String plainXml, String timestamp, String nonce);
}
