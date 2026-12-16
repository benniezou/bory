package com.bory.gad.vendor.dto;

/**
 * 状态动作请求（启用 / 暂停 / 关闭）。
 *
 * <p>预览与执行共用。version 是前端手上那份详情里的版本号，
 * 执行时必须与库中 version_no 相等——这是「防止基于过期页面做决定」的唯一手段。
 *
 * <p>不使用 jakarta.validation：仓库没有 pom，无法确认 Bean Validation 在 classpath，
 * 校验一律在 Service 里显式做。
 */
public class VendorActionRequest {

    private Long id;

    private Integer version;

    /** ACTIVATE / SUSPEND / CLOSE。 */
    private String actionCode;

    /** 变更原因，暂停与关闭建议必填，启用可空（DDL 的 reason 已放开 NULL）。 */
    private String reason;

    public VendorActionRequest() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public String getActionCode() {
        return actionCode;
    }

    public void setActionCode(String actionCode) {
        this.actionCode = actionCode;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
