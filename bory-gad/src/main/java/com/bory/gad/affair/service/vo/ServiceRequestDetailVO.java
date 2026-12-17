package com.bory.gad.affair.service.vo;

import java.util.List;

/** 行政服务申请详情视图（含明细、处理记录与评价）。 */
public class ServiceRequestDetailVO extends ServiceRequestVO {

    private List<ServiceRequestLineVO> lines;

    private List<ServiceHandlingRecordVO> handlingRecords;

    private ServiceEvaluationVO evaluation;

    public List<ServiceRequestLineVO> getLines() { return lines; }
    public void setLines(List<ServiceRequestLineVO> lines) { this.lines = lines; }
    public List<ServiceHandlingRecordVO> getHandlingRecords() { return handlingRecords; }
    public void setHandlingRecords(List<ServiceHandlingRecordVO> handlingRecords) { this.handlingRecords = handlingRecords; }
    public ServiceEvaluationVO getEvaluation() { return evaluation; }
    public void setEvaluation(ServiceEvaluationVO evaluation) { this.evaluation = evaluation; }
}
