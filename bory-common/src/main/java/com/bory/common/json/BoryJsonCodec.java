package com.bory.common.json;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

/**
 * BORY 统一 JSON 编解码接口。
 *
 * <p>业务模块只依赖本接口，不直接使用 Jackson 的 mapper，以保证全仓库只有一套 JSON 规则。
 * 输出规则与原 fastjson2 的 {@code JSON.toJSONString} 保持一致（省略值为 null 的字段）。</p>
 *
 * @author bory
 */
public interface BoryJsonCodec
{
    /**
     * 对象转为 JSON 字符串，值为 null 的字段不输出。
     *
     * @param value 待序列化的对象
     * @return JSON 字符串，入参为 null 时返回 "null"
     * @throws BoryJsonException 序列化失败
     */
    String toJson(Object value);

    /**
     * JSON 字符串转为对象。
     *
     * @param json JSON 字符串，为 null 或空白时返回 null
     * @param targetType 目标类型
     * @return 目标对象
     * @throws BoryJsonException 格式非法或无法转换
     */
    <T> T fromJson(String json, Class<T> targetType);

    /**
     * JSON 字符串转为泛型对象，例如 {@code List<Map<String, Object>>}。
     *
     * @param json JSON 字符串，为 null 或空白时返回 null
     * @param targetType 泛型类型，使用 {@link BoryTypeReference}
     * @return 目标对象
     * @throws BoryJsonException 格式非法或无法转换
     */
    <T> T fromJson(String json, TypeReference<T> targetType);

    /**
     * 对象转换，例如实体转 VO。
     *
     * @param source 源对象
     * @param targetType 目标类型
     * @return 目标对象
     * @throws BoryJsonException 无法转换
     */
    <T> T convert(Object source, Class<T> targetType);

    /**
     * 对象转换，支持泛型目标类型。
     *
     * @param source 源对象
     * @param targetType 泛型类型
     * @return 目标对象
     * @throws BoryJsonException 无法转换
     */
    <T> T convert(Object source, TypeReference<T> targetType);

    /**
     * 读取为只读树模型，供原先使用 JSONObject 遍历的场景使用。
     *
     * @param json JSON 字符串
     * @return 树节点，入参为 null 或空白时返回 null
     * @throws BoryJsonException 格式非法
     */
    JsonNode readTree(String json);

    /**
     * 是否为可解析的 JSON。仅表示语法可解析，不代表业务合法。
     *
     * @param json JSON 字符串
     * @return 可解析返回 true；null 或空白返回 false
     */
    boolean isValid(String json);
}
