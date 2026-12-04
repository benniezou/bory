
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.eb.params.page.EbPageVo;
import com.bory.weaver.pojo.eb.res.page.EbPageConfigResultVo;
import com.bory.weaver.pojo.eb.res.page.EbPageNavResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class EbPageService {
    public EbPageConfigResultVo getConfig(EbPageVo ebPageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", ebPageVo.getAccessToken());
        paramMap.put("userid", ebPageVo.getUserid());
        paramMap.put("pageId", ebPageVo.getPageId());
        paramMap.put("compId", ebPageVo.getCompId());
        String resJson = HttpUtils.sendGet(host + "/api/ebuilder/coms/common/getConfig", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, EbPageConfigResultVo.class);
    }

    public EbPageNavResultVo getNavData(EbPageVo ebPageVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", ebPageVo.getAccessToken());
        paramMap.put("userid", ebPageVo.getUserid());
        paramMap.put("pageId", ebPageVo.getPageId());
        paramMap.put("compId", ebPageVo.getCompId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/coms/navmenu/getData", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, EbPageNavResultVo.class);
    }
}

