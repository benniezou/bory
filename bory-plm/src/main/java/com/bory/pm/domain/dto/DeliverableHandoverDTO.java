package com.bory.pm.domain.dto;

/**
 * 交付物移交请求（pm-spec §8.2 /{id}/handover：触发 HANDOVER 态 + 版本 frozen_flag=1，
 * 总体不变量二）
 *
 * @author bory
 * @date 2026-12-27
 */
public class DeliverableHandoverDTO
{
    /** 乐观锁版本号 */
    private Integer version;
    private String remark;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
