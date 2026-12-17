package com.bory.inventory.domain.dto;

import jakarta.validation.constraints.Size;

/**
 * 入库单过账请求
 * <p>
 * requestId 由前端为每次「点击过账」生成一个唯一值；网络重试时携带同一个值，
 * 后端命中已过账且请求号一致则直接返回成功，不重复加库存。
 * 不传时退化为按单据固定值 POST-{id}，同一单据也只能过账一次。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class ReceiptPostRequest
{
    /** 过账幂等请求号 */
    @Size(max = 64, message = "过账幂等请求号长度不能超过64个字符")
    private String requestId;

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
}
