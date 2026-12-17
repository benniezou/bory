package com.bory.gad.vehicle.safety.dto;

/** 叉车运行异常登记请求。 */
public class ForkliftOperationAbnormalRequest {

    private String abnormalDescription;

    public String getAbnormalDescription() { return abnormalDescription; }
    public void setAbnormalDescription(String abnormalDescription) { this.abnormalDescription = abnormalDescription; }
}
