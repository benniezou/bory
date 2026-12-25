package com.bory.weaver.http;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryTypeReference;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.http.HttpUtils;
import tools.jackson.databind.JsonNode;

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
        String resJson = HttpUtils.sendPostJson(url, BoryJson.wire().toJson(paramMap), headers);
        JsonNode body = E10JsonParser.parseE10Json(resJson, "E10 数据接口");
        JsonNode codeNode = body.get("code");
        String code = codeNode == null || codeNode.isNull() ? null : codeNode.asString();
        JsonNode statusNode = body.get("status");
        Integer status = statusNode == null || statusNode.isNull() ? null : statusNode.asInt();
        boolean error = (code != null && !SUCCESS_CODES.contains(code))
                || (status != null && status != 200);
        if (error) {
            JsonNode msgNode = body.get("msg");
            String msg = msgNode == null || msgNode.isNull() ? null : msgNode.asString();
            log.error("E10 数据接口返回错误：url={}, code={}, status={}, msg={}", url, code, status, msg);
            throw new ServiceException("E10 数据接口返回错误：[" + code + "]" + msg);
        }
        JsonNode dataNode = body.get("data");
        if (dataNode == null) {
            log.error("E10 数据接口返回缺少 data 字段：url={}, 顶层键数={}", url, body.size());
            throw new ServiceException("E10 数据接口返回结构异常：缺少 data 字段");
        }
        if (dataNode.isNull()) {
            // 对齐迁移前契约：data 键存在但为 JSON null 时返回空列表而非失败
            return Collections.emptyList();
        }
        List<?> list = BoryJson.wire().convert(dataNode, new BoryTypeReference<List<Object>>() {});
        return list == null ? Collections.emptyList() : list;
    }
}
