package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class EsbTableService {
    public List<?> getEsbTable(String url, HashMap<String, Object> paramMap, Map<String, String> headers) {
        String resJson = HttpUtils.sendPostJson(url , JSONObject.toJSONString(paramMap), headers);
        return  JSONObject.parseObject(resJson).getList("data", Object.class);
    }
}
