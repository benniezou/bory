package com.bory.weaver.http;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.HttpUtils;

/**
 * 泛微 E10 ESB 数据查询客户端。
 *
 * <p>入参 JSON 体（含 access_token 与接口参数）POST 到 {@code auth_corp.base_url + auth_definition.api_url}，
 * 解析返回体的 {@code data} 列表。E10 返回错误码/失效令牌时抛出可读的 {@link ServiceException}，
 * 不再在 {@code data} 缺失时抛 NPE 或把空结果当成“无数据”。</p>
 */
@Service
public class EsbTableService {
    private static final Logger log = LoggerFactory.getLogger(EsbTableService.class);

    /** E10 各类接口约定俗成的成功码（不同版本/模块存在 0、200、SUCCESS 三种写法） */
    private static final Set<String> SUCCESS_CODES = Set.of("0", "200", "SUCCESS", "success");

    public List<?> getEsbTable(String url, HashMap<String, Object> paramMap, Map<String, String> headers) {
        String resJson = HttpUtils.sendPostJson(url, JSONObject.toJSONString(paramMap), headers);
        if (StringUtils.isBlank(resJson)) {
            throw new ServiceException("E10 数据接口无响应或返回为空，请检查接口地址与网络");
        }
        JSONObject body;
        try {
            body = JSONObject.parseObject(resJson);
        } catch (JSONException e) {
            throw new ServiceException("E10 数据接口返回不是合法 JSON，请检查接口地址配置");
        }
        if (body == null) {
            throw new ServiceException("E10 数据接口返回不是合法 JSON 对象");
        }
        String code = body.getString("code");
        Integer status = body.getInteger("status");
        boolean error = (code != null && !SUCCESS_CODES.contains(code))
                || (status != null && status != 200);
        if (error) {
            String msg = body.getString("msg");
            log.error("E10 数据接口返回错误：url={}, code={}, status={}, msg={}", url, code, status, msg);
            throw new ServiceException("E10 数据接口返回错误：[" + code + "]" + msg);
        }
        if (!body.containsKey("data")) {
            log.error("E10 数据接口返回缺少 data 字段：url={}, keys={}", url, body.keySet());
            throw new ServiceException("E10 数据接口返回结构异常：缺少 data 字段");
        }
        List<?> list = body.getList("data", Object.class);
        return list == null ? Collections.emptyList() : list;
    }
}
