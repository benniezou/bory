
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.integration.params.IntegrationRequestVo;
import com.bory.weaver.pojo.integration.res.IntegrationResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * 集成服务
 * <p>提供与外部系统集成的同步调用能力</p>
 *
 * @author bory
 */
public class IntegrationService {

    /**
     * 同步调用外部集成接口
     *
     * @param integrationVo 集成请求参数
     * @param host 目标服务地址
     * @param headers 请求头
     * @return 集成响应结果
     */
    public IntegrationResultVo doSync(IntegrationRequestVo integrationVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", integrationVo.getAccessToken());
        paramMap.put("channelIds", integrationVo.getChannelIds());
        paramMap.put("requestIds", integrationVo.getRequestIds());
        String resJson = HttpUtils.sendPostJson(host + "/api/intiascore/v1/doSync", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, IntegrationResultVo.class);
    }
}

