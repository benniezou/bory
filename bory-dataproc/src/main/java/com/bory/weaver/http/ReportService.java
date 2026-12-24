
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.workreport.params.WorkReportVo;
import com.bory.weaver.pojo.workreport.res.WorkReportResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class ReportService {
    public WorkReportResultVo createReportV2(WorkReportVo workReportVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", workReportVo.getAccessToken());
        paramMap.put("userid", workReportVo.getUserid());
        paramMap.put("year", workReportVo.getYear());
        paramMap.put("serialNumber", workReportVo.getSerialNumber());
        paramMap.put("type", workReportVo.getType());
        paramMap.put("content", workReportVo.getContent());
        paramMap.put("summary", workReportVo.getSummary());
        paramMap.put("plan", workReportVo.getPlan());
        String resJson = HttpUtils.sendPost(host + "/workreport/v2/createWorkreport", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkReportResultVo.class);
    }

    public MessageResult updateReportV2(WorkReportVo workReportVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", workReportVo.getAccessToken());
        paramMap.put("userid", workReportVo.getUserid());
        paramMap.put("workreportId", workReportVo.getWorkreportId());
        paramMap.put("paramName", workReportVo.getParamName());
        paramMap.put("paramVal", workReportVo.getParamVal());
        String resJson = HttpUtils.sendPost(host + "/workreport/v2/updateWorkreport", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public WorkReportResultVo queryReportV2(WorkReportVo workReportVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", workReportVo.getAccessToken());
        paramMap.put("userIds", workReportVo.getUserIds());
        paramMap.put("startDate", workReportVo.getStartDate());
        paramMap.put("endDate", workReportVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/workreport/v2/queryWorkreport", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkReportResultVo.class);
    }

    public WorkReportResultVo queryReportStaV2(WorkReportVo workReportVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", workReportVo.getAccessToken());
        paramMap.put("userIds", workReportVo.getUserIds());
        paramMap.put("year", workReportVo.getYear());
        paramMap.put("type", workReportVo.getType());
        String resJson = HttpUtils.sendPost(host + "/workreport/v2/queryWorkreportSta", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, WorkReportResultVo.class);
    }
}

