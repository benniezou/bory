package com.bory.weaver.pojo.dept.params;

import java.io.Serializable;
import java.util.List;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * E10 同步部门请求体（POST /papi/openapi/api/hrm/restful/syncDepartment，application/json）。
 *
 * <p>参数对齐 E10 官方「同步部门」文档：access_token、data（部门对象数组）、dataRule（数据规则，
 * 决定按 id/name/code 等规则检查唯一，命中则更新否则新增）。</p>
 */
public class DeptSyncRequest implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 调用接口凭证 */
    @JSONField(name = "access_token")
    @JsonProperty("access_token")
    private String accessToken;

    /** 部门对象数组 */
    private List<DeptSyncData> data;

    /** 数据规则（必填） */
    private DeptSyncDataRule dataRule;

    public DeptSyncRequest()
    {
    }

    public DeptSyncRequest(String accessToken, List<DeptSyncData> data, DeptSyncDataRule dataRule)
    {
        this.accessToken = accessToken;
        this.data = data;
        this.dataRule = dataRule;
    }

    public String getAccessToken()
    {
        return accessToken;
    }

    public void setAccessToken(String accessToken)
    {
        this.accessToken = accessToken;
    }

    public List<DeptSyncData> getData()
    {
        return data;
    }

    public void setData(List<DeptSyncData> data)
    {
        this.data = data;
    }

    public DeptSyncDataRule getDataRule()
    {
        return dataRule;
    }

    public void setDataRule(DeptSyncDataRule dataRule)
    {
        this.dataRule = dataRule;
    }
}
