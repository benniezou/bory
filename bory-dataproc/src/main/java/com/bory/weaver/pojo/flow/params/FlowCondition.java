
package com.bory.weaver.pojo.flow.params;

import java.io.Serializable;
import java.util.List;

public class FlowCondition
implements Serializable {
    private Long creatorSubCompany;
    private String workflowid;
    private Long creater;
    private String createdate;
    private String requestname;
    private String creatorcode;
    private String receivedate;
    private String operatedate;
    private Integer requestlevel;
    private Long creatorDepartment;
    private String requestmark;
    private String workflowtype;
    private List<Integer> flowStatusList;
    private UnOperatorParam unOperatorParam;
    private String currentNodeId;

    public String getCurrentNodeId() {
        return this.currentNodeId;
    }

    public void setCurrentNodeId(String currentNodeId) {
        this.currentNodeId = currentNodeId;
    }

    public UnOperatorParam getUnOperatorParam() {
        return this.unOperatorParam;
    }

    public void setUnOperatorParam(UnOperatorParam unOperatorParam) {
        this.unOperatorParam = unOperatorParam;
    }

    public String getRequestname() {
        return this.requestname;
    }

    public void setRequestname(String requestname) {
        this.requestname = requestname;
    }

    public String getCreatorcode() {
        return this.creatorcode;
    }

    public void setCreatorcode(String creatorcode) {
        this.creatorcode = creatorcode;
    }

    public String getReceivedate() {
        return this.receivedate;
    }

    public void setReceivedate(String receivedate) {
        this.receivedate = receivedate;
    }

    public String getOperatedate() {
        return this.operatedate;
    }

    public void setOperatedate(String operatedate) {
        this.operatedate = operatedate;
    }

    public Integer getRequestlevel() {
        return this.requestlevel;
    }

    public void setRequestlevel(Integer requestlevel) {
        this.requestlevel = requestlevel;
    }

    public Long getCreatorDepartment() {
        return this.creatorDepartment;
    }

    public void setCreatorDepartment(Long creatorDepartment) {
        this.creatorDepartment = creatorDepartment;
    }

    public String getRequestmark() {
        return this.requestmark;
    }

    public void setRequestmark(String requestmark) {
        this.requestmark = requestmark;
    }

    public String getWorkflowtype() {
        return this.workflowtype;
    }

    public void setWorkflowtype(String workflowtype) {
        this.workflowtype = workflowtype;
    }

    public List<Integer> getFlowStatusList() {
        return this.flowStatusList;
    }

    public void setFlowStatusList(List<Integer> flowStatusList) {
        this.flowStatusList = flowStatusList;
    }

    public Long getCreatorSubCompany() {
        return this.creatorSubCompany;
    }

    public void setCreatorSubCompany(Long creatorSubCompany) {
        this.creatorSubCompany = creatorSubCompany;
    }

    public String getWorkflowid() {
        return this.workflowid;
    }

    public void setWorkflowid(String workflowid) {
        this.workflowid = workflowid;
    }

    public Long getCreater() {
        return this.creater;
    }

    public void setCreater(Long creater) {
        this.creater = creater;
    }

    public String getCreatedate() {
        return this.createdate;
    }

    public void setCreatedate(String createdate) {
        this.createdate = createdate;
    }
}

