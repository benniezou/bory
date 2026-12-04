
package com.bory.weaver.pojo.message.params;

import com.bory.weaver.pojo.message.params.vo.MessageEntity;
import com.bory.weaver.pojo.message.params.vo.MessageOperator;
import com.bory.weaver.pojo.message.params.vo.MessageReciver;
import com.bory.weaver.pojo.message.params.vo.MessageSender;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class MessageVo
implements Serializable {
    private String accessToken;
    private String text;
    private String title;
    private String tenantKey;
    private Long employeeId;
    private String name;
    private Integer eventId;
    private Integer moduleId;
    private List<MessageReciver> recivers;
    private MessageSender sender;
    private String pageSize;
    private String pageNo;
    private String nodeId;
    private String s_time_tamp;
    private String e_time_tamp;
    private List<String> modules;
    private Integer orderType;
    private Long creater;
    private List<String> importances;
    private Integer statue;
    private Integer joinType;
    private Integer dealStatue;
    private String templateId;
    private String s_time;
    private String e_time;
    private Long creator;
    private List<Long> entityIds;
    private String module;
    private Long userid;
    private Long watchNodeId;
    private Integer importance;
    private Map<String, Object> dynamicParams;
    private String sysContent;
    private List<String> phones;
    private MessageEntity entity;
    private MessageOperator operator;
    private List<Long> msgIds;
    private Integer flag;
    private String entityId;
    private Long msgId;

    public Map<String, Object> getDynamicParams() {
        return this.dynamicParams;
    }

    public void setDynamicParams(Map<String, Object> dynamicParams) {
        this.dynamicParams = dynamicParams;
    }

    public String getSysContent() {
        return this.sysContent;
    }

    public void setSysContent(String sysContent) {
        this.sysContent = sysContent;
    }

    public List<String> getPhones() {
        return this.phones;
    }

    public void setPhones(List<String> phones) {
        this.phones = phones;
    }

    public List<Long> getEntityIds() {
        return this.entityIds;
    }

    public void setEntityIds(List<Long> entityIds) {
        this.entityIds = entityIds;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public Long getWatchNodeId() {
        return this.watchNodeId;
    }

    public void setWatchNodeId(Long watchNodeId) {
        this.watchNodeId = watchNodeId;
    }

    public Integer getImportance() {
        return this.importance;
    }

    public void setImportance(Integer importance) {
        this.importance = importance;
    }

    public Long getCreator() {
        return this.creator;
    }

    public void setCreator(Long creator) {
        this.creator = creator;
    }

    public Integer getStatue() {
        return this.statue;
    }

    public void setStatue(Integer statue) {
        this.statue = statue;
    }

    public Integer getJoinType() {
        return this.joinType;
    }

    public void setJoinType(Integer joinType) {
        this.joinType = joinType;
    }

    public Integer getDealStatue() {
        return this.dealStatue;
    }

    public void setDealStatue(Integer dealStatue) {
        this.dealStatue = dealStatue;
    }

    public String getTemplateId() {
        return this.templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getS_time() {
        return this.s_time;
    }

    public void setS_time(String s_time) {
        this.s_time = s_time;
    }

    public String getE_time() {
        return this.e_time;
    }

    public void setE_time(String e_time) {
        this.e_time = e_time;
    }

    public String getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(String pageSize) {
        this.pageSize = pageSize;
    }

    public String getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(String pageNo) {
        this.pageNo = pageNo;
    }

    public String getNodeId() {
        return this.nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    public String getS_time_tamp() {
        return this.s_time_tamp;
    }

    public void setS_time_tamp(String s_time_tamp) {
        this.s_time_tamp = s_time_tamp;
    }

    public String getE_time_tamp() {
        return this.e_time_tamp;
    }

    public void setE_time_tamp(String e_time_tamp) {
        this.e_time_tamp = e_time_tamp;
    }

    public List<String> getModules() {
        return this.modules;
    }

    public void setModules(List<String> modules) {
        this.modules = modules;
    }

    public Integer getOrderType() {
        return this.orderType;
    }

    public void setOrderType(Integer orderType) {
        this.orderType = orderType;
    }

    public Long getCreater() {
        return this.creater;
    }

    public void setCreater(Long creater) {
        this.creater = creater;
    }

    public List<String> getImportances() {
        return this.importances;
    }

    public void setImportances(List<String> importances) {
        this.importances = importances;
    }

    public MessageSender getSender() {
        return this.sender;
    }

    public void setSender(MessageSender sender) {
        this.sender = sender;
    }

    public List<Long> getMsgIds() {
        return this.msgIds;
    }

    public void setMsgIds(List<Long> msgIds) {
        this.msgIds = msgIds;
    }

    public Integer getFlag() {
        return this.flag;
    }

    public void setFlag(Integer flag) {
        this.flag = flag;
    }

    public String getEntityId() {
        return this.entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public Long getMsgId() {
        return this.msgId;
    }

    public void setMsgId(Long msgId) {
        this.msgId = msgId;
    }

    public MessageOperator getOperator() {
        return this.operator;
    }

    public void setOperator(MessageOperator operator) {
        this.operator = operator;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getText() {
        return this.text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public Long getEmployeeId() {
        return this.employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getEventId() {
        return this.eventId;
    }

    public void setEventId(Integer eventId) {
        this.eventId = eventId;
    }

    public Integer getModuleId() {
        return this.moduleId;
    }

    public void setModuleId(Integer moduleId) {
        this.moduleId = moduleId;
    }

    public List<MessageReciver> getRecivers() {
        return this.recivers;
    }

    public void setRecivers(List<MessageReciver> recivers) {
        this.recivers = recivers;
    }

    public MessageEntity getEntity() {
        return this.entity;
    }

    public void setEntity(MessageEntity entity) {
        this.entity = entity;
    }
}

