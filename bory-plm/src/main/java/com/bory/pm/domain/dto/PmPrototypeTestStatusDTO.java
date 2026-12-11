package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 试制测试状态推进请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmPrototypeTestStatusDTO
{
    /** 必填（乐观锁） */
    @NotNull(message = "请求缺少试制记录的版本号，请刷新页面后重试")
    private Integer version;
    /** erp_pm_prototype_test_status：PENDING/TESTING/PASSED/FAILED */
    @NotBlank(message = "测试状态不能为空")
    private String testStatus;
    private String remark;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getTestStatus() { return testStatus; }
    public void setTestStatus(String testStatus) { this.testStatus = testStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
