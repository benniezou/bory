
package com.bory.weaver.pojo.odoc.res;

import java.io.Serializable;
import java.util.List;

public class OdocData
implements Serializable {
    private String id;
    private String requestname;
    private String workflowid;
    private String workflow_path;
    private String request_id;
    private String doc_id;
    private Integer official_type;
    private Integer requestlevel;
    private String nodeid;
    private Long receivedatetime;
    private Long viewdatetime;
    private String sender;
    private String send_date;
    private Integer readstatus;
    private String nodeId;
    private String requestNameShow;
    private List<SenderInside> sender_inside;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRequestname() {
        return this.requestname;
    }

    public void setRequestname(String requestname) {
        this.requestname = requestname;
    }

    public String getWorkflowid() {
        return this.workflowid;
    }

    public void setWorkflowid(String workflowid) {
        this.workflowid = workflowid;
    }

    public String getWorkflow_path() {
        return this.workflow_path;
    }

    public void setWorkflow_path(String workflow_path) {
        this.workflow_path = workflow_path;
    }

    public String getRequest_id() {
        return this.request_id;
    }

    public void setRequest_id(String request_id) {
        this.request_id = request_id;
    }

    public String getDoc_id() {
        return this.doc_id;
    }

    public void setDoc_id(String doc_id) {
        this.doc_id = doc_id;
    }

    public Integer getOfficial_type() {
        return this.official_type;
    }

    public void setOfficial_type(Integer official_type) {
        this.official_type = official_type;
    }

    public Integer getRequestlevel() {
        return this.requestlevel;
    }

    public void setRequestlevel(Integer requestlevel) {
        this.requestlevel = requestlevel;
    }

    public String getNodeid() {
        return this.nodeid;
    }

    public void setNodeid(String nodeid) {
        this.nodeid = nodeid;
    }

    public Long getReceivedatetime() {
        return this.receivedatetime;
    }

    public void setReceivedatetime(Long receivedatetime) {
        this.receivedatetime = receivedatetime;
    }

    public Long getViewdatetime() {
        return this.viewdatetime;
    }

    public void setViewdatetime(Long viewdatetime) {
        this.viewdatetime = viewdatetime;
    }

    public String getSender() {
        return this.sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getSend_date() {
        return this.send_date;
    }

    public void setSend_date(String send_date) {
        this.send_date = send_date;
    }

    public Integer getReadstatus() {
        return this.readstatus;
    }

    public void setReadstatus(Integer readstatus) {
        this.readstatus = readstatus;
    }

    public String getNodeId() {
        return this.nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    public String getRequestNameShow() {
        return this.requestNameShow;
    }

    public void setRequestNameShow(String requestNameShow) {
        this.requestNameShow = requestNameShow;
    }

    public List<SenderInside> getSender_inside() {
        return this.sender_inside;
    }

    public void setSender_inside(List<SenderInside> sender_inside) {
        this.sender_inside = sender_inside;
    }
}

