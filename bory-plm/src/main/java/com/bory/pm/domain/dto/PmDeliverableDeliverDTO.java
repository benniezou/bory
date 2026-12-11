package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 项目交付物交付确认请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmDeliverableDeliverDTO
{
    /** 必填（乐观锁） */
    @NotNull(message = "请求缺少交付物的版本号，请刷新页面后重试")
    private Integer version;
    private String remark;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
