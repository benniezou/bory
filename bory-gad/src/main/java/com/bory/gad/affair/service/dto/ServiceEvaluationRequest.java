package com.bory.gad.affair.service.dto;

/** 行政服务评价提交请求。 */
public class ServiceEvaluationRequest {

    private Integer serviceScore;

    private Integer responseScore;

    private Integer qualityScore;

    private String evaluationContent;

    public Integer getServiceScore() { return serviceScore; }
    public void setServiceScore(Integer serviceScore) { this.serviceScore = serviceScore; }
    public Integer getResponseScore() { return responseScore; }
    public void setResponseScore(Integer responseScore) { this.responseScore = responseScore; }
    public Integer getQualityScore() { return qualityScore; }
    public void setQualityScore(Integer qualityScore) { this.qualityScore = qualityScore; }
    public String getEvaluationContent() { return evaluationContent; }
    public void setEvaluationContent(String evaluationContent) { this.evaluationContent = evaluationContent; }
}
