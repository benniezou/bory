package com.bory.gad.resource.exchange.dto;

/** 办公资源导出任务失败请求。 */
public class ResourceExportFailRequest {

    private String errorMessage;

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
