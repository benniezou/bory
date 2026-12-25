package com.bory.eam.inspection.dto;

import java.math.BigDecimal;

/** 规则判定结果。 */
public class InspRuleOutcome {

    private boolean abnormal;
    private String level;
    private String reason;

    public InspRuleOutcome() {
    }

    public InspRuleOutcome(boolean abnormal, String level, String reason) {
        this.abnormal = abnormal;
        this.level = level;
        this.reason = reason;
    }

    public boolean isAbnormal() { return abnormal; }
    public void setAbnormal(boolean abnormal) { this.abnormal = abnormal; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
