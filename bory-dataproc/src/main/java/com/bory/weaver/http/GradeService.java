
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.grade.params.GradeVo;
import com.bory.weaver.pojo.grade.res.GradeResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

public class GradeService {
    public GradeResultVo listGradeV2(GradeVo gradeVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", gradeVo.getAccessToken());
        paramMap.put("gradeId", gradeVo.getGradeId());
        String resJson = HttpUtils.sendGet(host + "/grade/v2/list", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, GradeResultVo.class);
    }
}

