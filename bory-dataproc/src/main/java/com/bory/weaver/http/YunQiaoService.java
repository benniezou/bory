
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.yunqiao.params.YunQiaoRequestVo;
import com.bory.weaver.pojo.yunqiao.res.BindUserResultVo;
import com.bory.weaver.pojo.yunqiao.res.OaEmployeeResultVo;
import com.bory.weaver.pojo.yunqiao.res.ThirdEmployeeResultVo;
import com.bory.weaver.pojo.yunqiao.res.YunQiaoResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class YunQiaoService {
    public YunQiaoResultVo getAccessToken(YunQiaoRequestVo yunQiaoRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&agentKey=%s", yunQiaoRequestVo.getAccessToken(), yunQiaoRequestVo.getAgentKey());
        String resJson = HttpUtils.sendGet(host + "/api/eb/open/thirdapi/v1/getAccessToken", param, headers);
        return JSONObject.parseObject(resJson, YunQiaoResultVo.class);
    }

    public BindUserResultVo bindUser(YunQiaoRequestVo yunQiaoRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", yunQiaoRequestVo.getAccessToken());
        paramMap.put("corpKey", yunQiaoRequestVo.getCorpKey());
        paramMap.put("thirdUserId", yunQiaoRequestVo.getThirdUserId());
        paramMap.put("oaEmployeeId", yunQiaoRequestVo.getOaEmployeeId());
        String resJson = HttpUtils.sendGet(host + "/api/eb/open/hrm/v1/bindUser", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, BindUserResultVo.class);
    }

    public MessageResult unBindUser(YunQiaoRequestVo yunQiaoRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", yunQiaoRequestVo.getAccessToken());
        paramMap.put("corpKey", yunQiaoRequestVo.getCorpKey());
        paramMap.put("thirdUserId", yunQiaoRequestVo.getThirdUserId());
        paramMap.put("oaEmployeeId", yunQiaoRequestVo.getOaEmployeeId());
        String resJson = HttpUtils.sendGet(host + "/api/eb/open/hrm/v1/unBindUser", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public ThirdEmployeeResultVo getThirdUser(YunQiaoRequestVo yunQiaoRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&corpKey=%s&oaEmployeeId=%s", yunQiaoRequestVo.getAccessToken(), yunQiaoRequestVo.getCorpKey(), yunQiaoRequestVo.getOaEmployeeId());
        String resJson = HttpUtils.sendGet(host + "/api/eb/open/hrm/v1/getThirdUserByOaEmployeeId", param, headers);
        return JSONObject.parseObject(resJson, ThirdEmployeeResultVo.class);
    }

    public YunQiaoResultVo getOaUser(YunQiaoRequestVo yunQiaoRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&corpKey=%s&thirdUserId=%s", yunQiaoRequestVo.getAccessToken(), yunQiaoRequestVo.getCorpKey(), yunQiaoRequestVo.getThirdUserId());
        String resJson = HttpUtils.sendGet(host + "/api/eb/open/hrm/v1/getEmployeeIdByThirdUserId", param, headers);
        return JSONObject.parseObject(resJson, YunQiaoResultVo.class);
    }

    public OaEmployeeResultVo getOaUserInfo(YunQiaoRequestVo yunQiaoRequestVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&corpKey=%s&thirdUserId=%s", yunQiaoRequestVo.getAccessToken(), yunQiaoRequestVo.getCorpKey(), yunQiaoRequestVo.getThirdUserId());
        String resJson = HttpUtils.sendGet(host + "/api/eb/open/hrm/v1/getThirdUserByOaEmployeeId", param, headers);
        return JSONObject.parseObject(resJson, OaEmployeeResultVo.class);
    }
}

