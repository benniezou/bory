package com.bory.gad.site.office.dto;

/**
 * 启用 / 暂停 / 关闭动作请求。
 *
 * <p>expectedVersion 可选：已交付前端当前只传 reason。
 * 服务层在缺省时用数据库当前版本做 CAS，仍能挡住并发状态变化，但挡不住「客户端拿着旧页面提交」。
 * 前端补传版本号后应改为必填。
 */
public class OfficeSiteActionRequest {

    private String reason;

    private Integer expectedVersion;

    private String idempotencyKey;

    public OfficeSiteActionRequest() {
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Integer getExpectedVersion() {
        return expectedVersion;
    }

    public void setExpectedVersion(Integer expectedVersion) {
        this.expectedVersion = expectedVersion;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
}
