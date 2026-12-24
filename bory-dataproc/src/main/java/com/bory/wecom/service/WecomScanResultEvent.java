package com.bory.wecom.service;

/**
 * 扫码结果业务事件：验长度、去重、脱敏之后才发布，供业务侧订阅消费。
 *
 * <p>进程内事件，{@code resultStr} 需要交给业务方处理因此保留原文；
 * <b>订阅方不得把 resultStr 写进日志、异常信息或可导出的文本列</b>，
 * 需要留痕只用 {@code digest}。
 *
 * @param userId    登录态中的本系统用户标识（不是前端传的）
 * @param resultStr 扫码原文（不可信，禁止落日志）
 * @param scanType  扫码类型
 * @param digest    SHA-256(userid + NUL + resultStr)，用于幂等与留痕
 * @param epochSecond 事件时间
 * @author bory
 */
public record WecomScanResultEvent(String userId, String resultStr, String scanType,
                                   String digest, long epochSecond)
{
}
