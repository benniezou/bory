package com.bory.eam.inspection.dto;

import java.util.List;

/** 巡检任务保存草稿/提交请求。 */
public class InspTaskSaveRequest {

    private Integer submitVersion;
    private String remark;
    private List<InspResultInput> results;

    public Integer getSubmitVersion() { return submitVersion; }
    public void setSubmitVersion(Integer submitVersion) { this.submitVersion = submitVersion; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<InspResultInput> getResults() { return results; }
    public void setResults(List<InspResultInput> results) { this.results = results; }
}
