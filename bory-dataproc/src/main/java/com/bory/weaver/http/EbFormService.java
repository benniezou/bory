package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.eb.params.form.EbFormVo;
import com.bory.weaver.pojo.eb.res.form.EbFormAuthDetailResultVo;
import com.bory.weaver.pojo.eb.res.form.EbFormFieldResultVo;
import com.bory.weaver.pojo.eb.res.form.EbFormResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class EbFormService {
    public EbFormResultVo getAllDataCount(EbFormVo ebFormVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", ebFormVo.getAccessToken());
        paramMap.put("userid", ebFormVo.getUserid());
        paramMap.put("objId", ebFormVo.getObjId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/dataset/v1/getAllDataCount", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbFormResultVo.class);
    }

    public EbFormFieldResultVo getFields(EbFormVo ebFormVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", ebFormVo.getAccessToken());
        paramMap.put("userid", ebFormVo.getUserid());
        paramMap.put("objId", ebFormVo.getObjId());
        paramMap.put("isReturnDetail", ebFormVo.getIsReturnDetail());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/dataset/v1/getFields", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbFormFieldResultVo.class);
    }

    public EbFormAuthDetailResultVo getDetail(EbFormVo ebFormVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", ebFormVo.getAccessToken());
        paramMap.put("userid", ebFormVo.getUserid());
        paramMap.put("objId", ebFormVo.getObjId());
        paramMap.put("dataId", ebFormVo.getDataId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/dataset/v1/getDetail", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbFormAuthDetailResultVo.class);
    }
}

