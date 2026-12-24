
package com.bory.weaver.pojo.flow.params;

import com.bory.weaver.pojo.flow.params.vo.*;

import java.io.Serializable;
import java.util.List;

public class FlowVo
implements Serializable {
    private String accessToken;
    private Long userid;
    private Long id;
    private String datamap;
    private String flowName;
    private Long categoryId;
    private Integer pageNo;
    private Integer pageSize;
    private Long formId;
    private List<Long> formIds;
    private String type;
    private List<Long> flowIds;
    private List<Long> userIds;
    private String requestId;
    private String remark;
    private Integer isremind;
    private String otherParams;
    private FlowCondition condition;
    private String requestname;
    private String createdate;
    private String receivedate;
    private String operatedate;
    private Integer requestlevel;
    private Long creatorDepartment;
    private Long creatorSubCompany;
    private String creatorcode;
    private String requestmark;
    private String workflowid;
    private String workflowId;
    private String workflowtype;
    private Long creater;
    private Integer wfpCode;
    private String formData;
    private String Intervenorid;
    private String submitNodeId;
    private String enableIntervenor;
    private Integer SignType;
    private String param;
    private FlowFormData flowFormData;
    private Long userCurrentNodeId;
    private List<Integer> flowStatusList;
    private Long currentNodeId;
    private boolean addSignAndSubmit;
    private Integer nextNodeEditPurview;
    private Integer isModifiable;
    private Integer nodeType;
    private Integer mergeType;
    private Integer mergeValue;
    private Integer isParallel;
    private String operatorIds;
    private Integer signType;
    private String ccOperators;
    private Integer ccSignType;
    private FlowOtherParam flowOtherParam;
    private List<FlowReceiveOperator> flowReceiveOperators;
    private Long agentUserId;
    private Integer current;
    private List<FlowBackParam> backParam;
    private Integer backConsulType;
    private List<FlowBackConsulParam> backConsulParam;
    private Long mainRequestId;
    private boolean delete;
    private Long userIdStr;
    private Long subRequestId;
    private boolean enable;
    private Long fieldId;
    private AddShareDto addShareDto;
    private String agentExplain;
    private String beginDateTime;
    private String endDateTime;
    private Integer rangeType;
    private String rangeObjects;
    private Integer isAgentCreate;
    private Integer isAgentCreateSubWf;
    private Integer isAgentDeal;
    private Integer isAgentPendingWf;
    private Integer operateType;
    private String operateObjects;
    private List<Long> requestIds;
    private FlowParam flowParam;
    private String filterHide;
    private List<List<AddFreeNodeData>> addFreeNodeData;

    public String getFilterHide() {
        return this.filterHide;
    }

    public void setFilterHide(String filterHide) {
        this.filterHide = filterHide;
    }

    public FlowParam getFlowParam() {
        return this.flowParam;
    }

    public void setFlowParam(FlowParam flowParam) {
        this.flowParam = flowParam;
    }

    public List<Long> getRequestIds() {
        return this.requestIds;
    }

    public void setRequestIds(List<Long> requestIds) {
        this.requestIds = requestIds;
    }

    public String getAgentExplain() {
        return this.agentExplain;
    }

    public void setAgentExplain(String agentExplain) {
        this.agentExplain = agentExplain;
    }

    public String getBeginDateTime() {
        return this.beginDateTime;
    }

    public void setBeginDateTime(String beginDateTime) {
        this.beginDateTime = beginDateTime;
    }

    public String getEndDateTime() {
        return this.endDateTime;
    }

    public void setEndDateTime(String endDateTime) {
        this.endDateTime = endDateTime;
    }

    public Integer getRangeType() {
        return this.rangeType;
    }

    public void setRangeType(Integer rangeType) {
        this.rangeType = rangeType;
    }

    public String getRangeObjects() {
        return this.rangeObjects;
    }

    public void setRangeObjects(String rangeObjects) {
        this.rangeObjects = rangeObjects;
    }

    public Integer getIsAgentCreate() {
        return this.isAgentCreate;
    }

    public void setIsAgentCreate(Integer isAgentCreate) {
        this.isAgentCreate = isAgentCreate;
    }

    public Integer getIsAgentCreateSubWf() {
        return this.isAgentCreateSubWf;
    }

    public void setIsAgentCreateSubWf(Integer isAgentCreateSubWf) {
        this.isAgentCreateSubWf = isAgentCreateSubWf;
    }

    public Integer getIsAgentDeal() {
        return this.isAgentDeal;
    }

    public void setIsAgentDeal(Integer isAgentDeal) {
        this.isAgentDeal = isAgentDeal;
    }

    public Integer getIsAgentPendingWf() {
        return this.isAgentPendingWf;
    }

    public void setIsAgentPendingWf(Integer isAgentPendingWf) {
        this.isAgentPendingWf = isAgentPendingWf;
    }

    public Integer getOperateType() {
        return this.operateType;
    }

    public void setOperateType(Integer operateType) {
        this.operateType = operateType;
    }

    public String getOperateObjects() {
        return this.operateObjects;
    }

    public void setOperateObjects(String operateObjects) {
        this.operateObjects = operateObjects;
    }

    public AddShareDto getAddShareDto() {
        return this.addShareDto;
    }

    public void setAddShareDto(AddShareDto addShareDto) {
        this.addShareDto = addShareDto;
    }

    public Long getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(Long fieldId) {
        this.fieldId = fieldId;
    }

    public boolean isEnable() {
        return this.enable;
    }

    public void setEnable(boolean enable) {
        this.enable = enable;
    }

    public Long getSubRequestId() {
        return this.subRequestId;
    }

    public void setSubRequestId(Long subRequestId) {
        this.subRequestId = subRequestId;
    }

    public Long getMainRequestId() {
        return this.mainRequestId;
    }

    public void setMainRequestId(Long mainRequestId) {
        this.mainRequestId = mainRequestId;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public Long getUserIdStr() {
        return this.userIdStr;
    }

    public void setUserIdStr(Long userIdStr) {
        this.userIdStr = userIdStr;
    }

    public Integer getBackConsulType() {
        return this.backConsulType;
    }

    public void setBackConsulType(Integer backConsulType) {
        this.backConsulType = backConsulType;
    }

    public List<FlowBackConsulParam> getBackConsulParam() {
        return this.backConsulParam;
    }

    public void setBackConsulParam(List<FlowBackConsulParam> backConsulParam) {
        this.backConsulParam = backConsulParam;
    }

    public List<FlowBackParam> getBackParam() {
        return this.backParam;
    }

    public void setBackParam(List<FlowBackParam> backParam) {
        this.backParam = backParam;
    }

    public Integer getCurrent() {
        return this.current;
    }

    public void setCurrent(Integer current) {
        this.current = current;
    }

    public Long getAgentUserId() {
        return this.agentUserId;
    }

    public void setAgentUserId(Long agentUserId) {
        this.agentUserId = agentUserId;
    }

    public FlowOtherParam getFlowOtherParam() {
        return this.flowOtherParam;
    }

    public void setFlowOtherParam(FlowOtherParam flowOtherParam) {
        this.flowOtherParam = flowOtherParam;
    }

    public List<FlowReceiveOperator> getFlowReceiveOperators() {
        return this.flowReceiveOperators;
    }

    public void setFlowReceiveOperators(List<FlowReceiveOperator> flowReceiveOperators) {
        this.flowReceiveOperators = flowReceiveOperators;
    }

    public Integer getNextNodeEditPurview() {
        return this.nextNodeEditPurview;
    }

    public void setNextNodeEditPurview(Integer nextNodeEditPurview) {
        this.nextNodeEditPurview = nextNodeEditPurview;
    }

    public Integer getIsModifiable() {
        return this.isModifiable;
    }

    public void setIsModifiable(Integer isModifiable) {
        this.isModifiable = isModifiable;
    }

    public Integer getNodeType() {
        return this.nodeType;
    }

    public void setNodeType(Integer nodeType) {
        this.nodeType = nodeType;
    }

    public Integer getMergeType() {
        return this.mergeType;
    }

    public void setMergeType(Integer mergeType) {
        this.mergeType = mergeType;
    }

    public Integer getMergeValue() {
        return this.mergeValue;
    }

    public void setMergeValue(Integer mergeValue) {
        this.mergeValue = mergeValue;
    }

    public Integer getIsParallel() {
        return this.isParallel;
    }

    public void setIsParallel(Integer isParallel) {
        this.isParallel = isParallel;
    }

    public String getOperatorIds() {
        return this.operatorIds;
    }

    public void setOperatorIds(String operatorIds) {
        this.operatorIds = operatorIds;
    }

    public String getCcOperators() {
        return this.ccOperators;
    }

    public void setCcOperators(String ccOperators) {
        this.ccOperators = ccOperators;
    }

    public Integer getCcSignType() {
        return this.ccSignType;
    }

    public void setCcSignType(Integer ccSignType) {
        this.ccSignType = ccSignType;
    }

    public List<List<AddFreeNodeData>> getAddFreeNodeData() {
        return this.addFreeNodeData;
    }

    public void setAddFreeNodeData(List<List<AddFreeNodeData>> addFreeNodeData) {
        this.addFreeNodeData = addFreeNodeData;
    }

    public Long getCurrentNodeId() {
        return this.currentNodeId;
    }

    public void setCurrentNodeId(Long currentNodeId) {
        this.currentNodeId = currentNodeId;
    }

    public boolean isAddSignAndSubmit() {
        return this.addSignAndSubmit;
    }

    public void setAddSignAndSubmit(boolean addSignAndSubmit) {
        this.addSignAndSubmit = addSignAndSubmit;
    }

    public List<Integer> getFlowStatusList() {
        return this.flowStatusList;
    }

    public void setFlowStatusList(List<Integer> flowStatusList) {
        this.flowStatusList = flowStatusList;
    }

    public Long getUserCurrentNodeId() {
        return this.userCurrentNodeId;
    }

    public void setUserCurrentNodeId(Long userCurrentNodeId) {
        this.userCurrentNodeId = userCurrentNodeId;
    }

    public FlowFormData getFlowFormData() {
        return this.flowFormData;
    }

    public void setFlowFormData(FlowFormData flowFormData) {
        this.flowFormData = flowFormData;
    }

    public FlowVo() {
    }

    public FlowVo(String accessToken, Long userid) {
        this.accessToken = accessToken;
        this.userid = userid;
    }

    public FlowVo(String accessToken, Long userid, Long formId, String type, String datamap, Integer pageNo, Integer pageSize) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.datamap = datamap;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.formId = formId;
        this.type = type;
    }

    public FlowVo(String accessToken, Long userid, List<Long> formIds) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.formIds = formIds;
    }

    public FlowVo(String accessToken, Long userid, String datamap, Integer pageNo, Integer pageSize) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.datamap = datamap;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }

    public FlowVo(String accessToken, Long userid, String type, String datamap, Integer pageNo, Integer pageSize) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.datamap = datamap;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.type = type;
    }

    public FlowVo(String accessToken, Long userid, Long formId, String param, Integer pageNo, Integer pageSize) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.formId = formId;
        this.param = param;
    }

    public FlowVo(String accessToken, Long userid, Integer pageNo, Integer pageSize) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }

    public FlowVo(String accessToken, Long userid, Long id, Integer pageNo, Integer pageSize) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.id = id;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }

    public FlowVo(String accessToken, Long userid, Long id) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.id = id;
    }

    public FlowVo(String access_token, Long userid, Long id, String datamap, String flowName) {
        this.accessToken = access_token;
        this.userid = userid;
        this.id = id;
        this.datamap = datamap;
        this.flowName = flowName;
    }

    public FlowVo(String accessToken, Long userid, Long id, String datamap) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.id = id;
        this.datamap = datamap;
    }

    public String getWorkflowId() {
        return this.workflowId;
    }

    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String access_token) {
        this.accessToken = access_token;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getDatamap() {
        return this.datamap;
    }

    public void setDatamap(String datamap) {
        this.datamap = datamap;
    }

    public String getFlowName() {
        return this.flowName;
    }

    public void setFlowName(String flowName) {
        this.flowName = flowName;
    }

    public Long getCategoryId() {
        return this.categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Integer getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public Long getFormId() {
        return this.formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public List<Long> getFormIds() {
        return this.formIds;
    }

    public void setFormIds(List<Long> formIds) {
        this.formIds = formIds;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public List<Long> getFlowIds() {
        return this.flowIds;
    }

    public void setFlowIds(List<Long> flowIds) {
        this.flowIds = flowIds;
    }

    public List<Long> getUserIds() {
        return this.userIds;
    }

    public void setUserIds(List<Long> userIds) {
        this.userIds = userIds;
    }

    public String getRequestId() {
        return this.requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getRemark() {
        return this.remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getIsremind() {
        return this.isremind;
    }

    public void setIsremind(Integer isremind) {
        this.isremind = isremind;
    }

    public String getOtherParams() {
        return this.otherParams;
    }

    public void setOtherParams(String otherParams) {
        this.otherParams = otherParams;
    }

    public FlowCondition getCondition() {
        return this.condition;
    }

    public void setCondition(FlowCondition condition) {
        this.condition = condition;
    }

    public String getRequestname() {
        return this.requestname;
    }

    public void setRequestname(String requestname) {
        this.requestname = requestname;
    }

    public String getCreatedate() {
        return this.createdate;
    }

    public void setCreatedate(String createdate) {
        this.createdate = createdate;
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

    public Long getCreatorSubCompany() {
        return this.creatorSubCompany;
    }

    public void setCreatorSubCompany(Long creatorSubCompany) {
        this.creatorSubCompany = creatorSubCompany;
    }

    public String getCreatorcode() {
        return this.creatorcode;
    }

    public void setCreatorcode(String creatorcode) {
        this.creatorcode = creatorcode;
    }

    public String getRequestmark() {
        return this.requestmark;
    }

    public void setRequestmark(String requestmark) {
        this.requestmark = requestmark;
    }

    public String getWorkflowid() {
        return this.workflowid;
    }

    public void setWorkflowid(String workflowid) {
        this.workflowid = workflowid;
    }

    public String getWorkflowtype() {
        return this.workflowtype;
    }

    public void setWorkflowtype(String workflowtype) {
        this.workflowtype = workflowtype;
    }

    public Long getCreater() {
        return this.creater;
    }

    public void setCreater(Long creater) {
        this.creater = creater;
    }

    public Integer getWfpCode() {
        return this.wfpCode;
    }

    public void setWfpCode(Integer wfpCode) {
        this.wfpCode = wfpCode;
    }

    public String getFormData() {
        return this.formData;
    }

    public void setFormData(String formData) {
        this.formData = formData;
    }

    public String getIntervenorid() {
        return this.Intervenorid;
    }

    public void setIntervenorid(String intervenorid) {
        this.Intervenorid = intervenorid;
    }

    public String getSubmitNodeId() {
        return this.submitNodeId;
    }

    public void setSubmitNodeId(String submitNodeId) {
        this.submitNodeId = submitNodeId;
    }

    public String getEnableIntervenor() {
        return this.enableIntervenor;
    }

    public void setEnableIntervenor(String enableIntervenor) {
        this.enableIntervenor = enableIntervenor;
    }

    public Integer getSignType() {
        return this.SignType;
    }

    public void setSignType(Integer signType) {
        this.SignType = signType;
    }

    public String getParam() {
        return this.param;
    }

    public void setParam(String param) {
        this.param = param;
    }
}

