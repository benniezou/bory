package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 交付物豁免请求（pm-spec §8.2 /{id}/waive；A03 PM-T40：豁免必须留原因且经授权，
 * WAIVED 并入 delivery_status 新值，≠作废/取消）
 *
 * @author bory
 * @date 2026-12-27
 */
public class DeliverableWaiveDTO
{
    /** 豁免原因（必填留痕） */
    @NotBlank(message = "豁免原因不能为空")
    private String reason;
    /** 乐观锁版本号 */
    private Integer version;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
