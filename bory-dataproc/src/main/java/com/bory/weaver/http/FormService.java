
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.form.params.FormVo;
import com.bory.weaver.pojo.form.res.ChangeFormResultVo;
import com.bory.weaver.pojo.form.res.DataReportResultV3;
import com.bory.weaver.pojo.form.res.FormResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class FormService {
    public FormResultVo createFormV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("formId", formVo.getFormId());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendPost(host + "/form/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo createDataReportByIdValV3(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("formId", formVo.getFormId());
        paramMap.put("jsonStr", formVo.getJsonStr());
        String resJson = HttpUtils.sendPost(host + "/form/v3/createDataReportByIdVal", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public MessageResult deleteFormV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("reportId", formVo.getReportId());
        String resJson = HttpUtils.sendPost(host + "/form/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public FormResultVo updateFormV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("reportId", formVo.getReportId());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendPost(host + "/form/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public MessageResult backFormV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("reportId", formVo.getReportId());
        String resJson = HttpUtils.sendPost(host + "/form/v2/back", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public FormResultVo classifyFormV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        String resJson = HttpUtils.sendGet(host + "/form/v2/classify", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo getFormByCategoryIdV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("categoryId", formVo.getCategoryId());
        String resJson = HttpUtils.sendGet(host + "/form/v2/getFormByCategoryId", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo getFieldByIdV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        String resJson = HttpUtils.sendGet(host + "/form/v2/getFieldById", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo getInfoByIDV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        String resJson = HttpUtils.sendGet(host + "/form/v2/getInfoByID", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo queryDataReportByIdV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        String resJson = HttpUtils.sendGet(host + "/form/v2/queryDataReportById", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public DataReportResultV3 queryDataReportByIdV3(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        String resJson = HttpUtils.sendGet(host + "/form/v3/queryDataReportById", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, DataReportResultV3.class);
    }

    public FormResultVo getTodoDataV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        String resJson = HttpUtils.sendGet(host + "/form/v2/getTodoData", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo getFinfishDataV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        String resJson = HttpUtils.sendGet(host + "/form/v2/getFinfishData", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo getInfoByIDAndParamV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendGet(host + "/form/v2/getInfoByIDAndParam", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo getDataInfoByIDAndParamV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendPost(host + "/form/v2/getDataInfoByIDAndParam", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo queryChangedReportsByFormIdV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendGet(host + "/form/v2/queryChangedReportsByFormId", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo queryChangedReportsByTypeV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("id", formVo.getId());
        paramMap.put("type", formVo.getType());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendGet(host + "/form/v2/queryChangedReportsByType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public ChangeFormResultVo queryChangedFormsV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendGet(host + "/form/v2/queryChangedForms", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, ChangeFormResultVo.class);
    }

    public FormResultVo queryChangedFormsByTypeV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("type", formVo.getType());
        paramMap.put("pageNo", formVo.getPageNo());
        paramMap.put("pageSize", formVo.getPageSize());
        paramMap.put("datamap", formVo.getDatamap());
        String resJson = HttpUtils.sendGet(host + "/form/v2/queryChangedFormsByType", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo createDataReportByJsonV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("formId", formVo.getFormId());
        paramMap.put("dataJson", formVo.getDataJson());
        String resJson = HttpUtils.sendPost(host + "/form/v2/createDataReportByJson", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }

    public FormResultVo getFieldOptionV2(FormVo formVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", formVo.getAccessToken());
        paramMap.put("userid", formVo.getUserid());
        paramMap.put("formId", formVo.getFormId());
        paramMap.put("fieldId", formVo.getFieldId());
        String resJson = HttpUtils.sendGet(host + "/api/formdatareport/v2/getFieldOption", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FormResultVo.class);
    }
}

