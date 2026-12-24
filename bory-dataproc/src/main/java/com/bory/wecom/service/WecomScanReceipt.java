package com.bory.wecom.service;

/**
 * 扫码结果回执：只含是否受理、是否重复与原文摘要，不回显 resultStr。
 *
 * @param accepted  true 表示本次已受理并发布事件
 * @param duplicate true 表示命中幂等窗口，已静默忽略
 * @param digest    原文摘要，供前端/排障关联，不含原文
 * @author bory
 */
public record WecomScanReceipt(boolean accepted, boolean duplicate, String digest)
{
}
