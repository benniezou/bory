package com.bory.gad.base.config.dto;

/**
 * 行政服务配置动作请求（启用/停用等原因）。
 */
public class ServiceConfigActionRequest {

    private String changeReason;

    public String getChangeReason() {
        return changeReason;
    }

    public void setChangeReason(String changeReason) {
        this.changeReason = changeReason;
    }
}
