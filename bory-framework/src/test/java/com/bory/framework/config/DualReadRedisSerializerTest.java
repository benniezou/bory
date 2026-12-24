package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.bory.common.core.domain.entity.DictData;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;

/**
 * fastjson2迁移 B3-pre：窗口期双读装配。
 * 写必须走 Jackson；读对「fastjson2 存量形状」逐类回退成功——重点覆盖顶层 List 的
 * 类型信息落位不对称（Jackson WRAPPER_ARRAY vs fastjson2 元素内 @type）。
 */
class DualReadRedisSerializerTest
{
    private final FastJson2JsonRedisSerializer<Object> legacy = new FastJson2JsonRedisSerializer<>(Object.class);

    @Test
    void writesUseJacksonFormat()
    {
        DualReadRedisSerializer dual = new DualReadRedisSerializer();
        String json = new String(dual.serialize(List.of(new DictData())), StandardCharsets.UTF_8);
        // 实测形状：顶层数组不带容器类型 id（Jackson 省略），@type 写在元素内——与 fastjson2
        // 的 bean @type 同位；存量读不回是字段级格式差（见 readsLegacy* 用例），双读仍必需。
        assertTrue(json.startsWith("[{\"@type\":\"com.bory.common.core.domain.entity.DictData\""),
                "写入未走 Jackson 形状: " + json);
    }

    @Test
    void readsLegacyLoginUserBytes()
    {
        User user = new User();
        user.setUserId(123L);
        user.setUserName("admin");
        LoginUser loginUser = new LoginUser(123L, 100L, user, new java.util.LinkedHashSet<>(List.of("admin")));
        loginUser.setToken("t-1");

        byte[] legacyBytes = legacy.serialize(loginUser);
        Object restored = new DualReadRedisSerializer().deserialize(legacyBytes);

        LoginUser rl = assertInstanceOf(LoginUser.class, restored);
        assertEquals("t-1", rl.getToken());
        assertEquals("admin", rl.getUser().getUserName());
    }

    /** 不对称主案：fastjson2 顶层 List<DictData>（裸数组+元素内 @type）Jackson 直读必败，靠回退 */
    @Test
    void readsLegacyDictDataListViaFallbackAndCounts()
    {
        DictData dictData = new DictData();
        dictData.setDictCode(2L);
        dictData.setDictType("sys_common_status");
        List<DictData> datas = new ArrayList<>(List.of(dictData));

        byte[] legacyBytes = legacy.serialize(datas);
        DualReadRedisSerializer dual = new DualReadRedisSerializer();
        Object restored = dual.deserialize(legacyBytes);

        List<?> list = assertInstanceOf(List.class, restored);
        DictData item = assertInstanceOf(DictData.class, list.get(0));
        assertEquals("sys_common_status", item.getDictType());
        assertEquals(1L, dual.getFallbackCount(), "回退必须命中计数");
    }

    @Test
    void readsLegacyScalarAndStringKeys()
    {
        DualReadRedisSerializer dual = new DualReadRedisSerializer();
        assertEquals("abc", dual.deserialize(legacy.serialize("abc")));
        assertEquals(5, dual.deserialize(legacy.serialize(5)));
    }

    @Test
    void roundTripsJacksonWrittenValuesWithoutFallback()
    {
        DualReadRedisSerializer dual = new DualReadRedisSerializer();
        User user = new User();
        user.setUserId(9L);
        user.setUserName("ops");
        Object restored = dual.deserialize(dual.serialize(new LoginUser(9L, 1L, user, new java.util.LinkedHashSet<>(List.of("x")))));
        assertInstanceOf(LoginUser.class, restored);
        assertEquals(0L, dual.getFallbackCount(), "新格式不应触发回退");
    }
}
