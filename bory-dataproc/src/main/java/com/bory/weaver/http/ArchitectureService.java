
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.architecture.params.ArchitectureVo;
import com.bory.weaver.pojo.architecture.res.ArchitectureEmployeeResultVo;
import com.bory.weaver.pojo.architecture.res.ArchitectureLogResultVo;
import com.bory.weaver.pojo.architecture.res.ArchitectureUrlResultVo;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class ArchitectureService {
    public ArchitectureEmployeeResultVo getEmployeeList(ArchitectureVo architectureVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", architectureVo.getAccessToken());
        paramMap.put("ids", architectureVo.getIds());
        String resJson = HttpUtils.sendPostJson(host + "/api/architecture/v1/external/query/employee/list", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, ArchitectureEmployeeResultVo.class);
    }

    public ArchitectureLogResultVo queryLinkLog(ArchitectureVo architectureVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", architectureVo.getAccessToken());
        paramMap.put("wid", architectureVo.getWid());
        paramMap.put("startTime", architectureVo.getStartTime());
        paramMap.put("endTime", architectureVo.getEndTime());
        String resJson = HttpUtils.sendPostJson(host + "/api/architecture/v1/external/query/link/log", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, ArchitectureLogResultVo.class);
    }

    public ArchitectureUrlResultVo getUrlMean(ArchitectureVo architectureVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", architectureVo.getAccessToken());
        paramMap.put("urlList", architectureVo.getUrlList());
        String resJson = HttpUtils.sendPostJson(host + "/api/architecture/v1/external/query/url/meaning", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, ArchitectureUrlResultVo.class);
    }
}

