
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.flow.params.FlowVo;
import com.bory.weaver.pojo.flow.res.WorkFlowRequestInfoResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class FnaService {
    public WorkFlowRequestInfoResultVo getWorkflowRequestV1(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        String resJson = HttpUtils.sendGet(host + "/api/fna/workflow/core/paService/v1/getWorkflowRequest", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkFlowRequestInfoResultVo.class);
    }

    public MessageResult saveFormData(FlowVo flowVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", flowVo.getAccessToken());
        paramMap.put("userid", flowVo.getUserid());
        paramMap.put("requestId", flowVo.getRequestId());
        paramMap.put("workflowId", flowVo.getWorkflowId());
        paramMap.put("userCurrentNodeId", flowVo.getUserCurrentNodeId());
        paramMap.put("formData", flowVo.getFlowFormData());
        String resJson = HttpUtils.sendPostJson(host + "/api/fna/workflow/core/paService/v1/saveFormData", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }
}

