package com.bory.pm.domain.dto;

/**
 * 项目阶段评审结果登记请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmPhaseGateDTO
{
    /** 字典 erp_pm_gate_result：PASS/CONDITIONAL_PASS/FAIL */
    private String gateResult;
    private String gateRemark;

    public String getGateResult() { return gateResult; }
    public void setGateResult(String gateResult) { this.gateResult = gateResult; }
    public String getGateRemark() { return gateRemark; }
    public void setGateRemark(String gateRemark) { this.gateRemark = gateRemark; }
}
