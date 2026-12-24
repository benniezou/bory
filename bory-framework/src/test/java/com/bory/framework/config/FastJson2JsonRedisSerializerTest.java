package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import org.junit.jupiter.api.Test;

/**
 * START-06-03：Redis 反序列化自动类型白名单按显式类收敛，禁止按 com.bory 包前缀放行任意类。
 */
class FastJson2JsonRedisSerializerTest
{
    private final FastJson2JsonRedisSerializer<Object> serializer =
            new FastJson2JsonRedisSerializer<>(Object.class);

    private Object deserialize(String json)
    {
        return serializer.deserialize(json.getBytes(StandardCharsets.UTF_8));
    }

    private String serialize(Object value)
    {
        return new String(serializer.serialize(value), StandardCharsets.UTF_8);
    }

    @Test
    void loginUserRoundTripPreservesTypeAndSessionFields()
    {
        User user = new User();
        user.setUserId(1234567890123456789L);
        user.setDeptId(100L);
        user.setUserName("admin");
        user.setParams(new HashMap<>(Map.of("source", "test")));
        Set<String> permissions = new LinkedHashSet<>(List.of("admin", "*:*:*"));
        LoginUser loginUser = new LoginUser(1234567890123456789L, 100L, user, permissions);
        loginUser.setToken("session-token");

        Object restored = deserialize(serialize(loginUser));

        LoginUser restoredLoginUser = assertInstanceOf(LoginUser.class, restored);
        assertEquals(1234567890123456789L, restoredLoginUser.getUserId());
        assertEquals(100L, restoredLoginUser.getDeptId());
        assertEquals("session-token", restoredLoginUser.getToken());
        assertEquals(permissions, restoredLoginUser.getPermissions());
        assertInstanceOf(User.class, restoredLoginUser.getUser());
        assertEquals("admin", restoredLoginUser.getUser().getUserName());
        assertEquals(1234567890123456789L, restoredLoginUser.getUser().getUserId());
    }

    @Test
    void dictDataListRoundTripPreservesElementType()
    {
        DictData dictData = new DictData();
        dictData.setDictCode(1L);
        dictData.setDictType("sys_user_sex");
        dictData.setDictLabel("男");
        dictData.setDictValue("0");
        dictData.setDictSort(1L);
        List<DictData> datas = new ArrayList<>(List.of(dictData));

        Object restored = deserialize(serialize(datas));

        List<?> restoredList = assertInstanceOf(List.class, restored);
        assertEquals(1, restoredList.size());
        DictData restoredData = assertInstanceOf(DictData.class, restoredList.get(0));
        assertEquals(1L, restoredData.getDictCode());
        assertEquals("sys_user_sex", restoredData.getDictType());
        assertEquals("男", restoredData.getDictLabel());
        assertEquals("0", restoredData.getDictValue());
    }

    @Test
    void sameUrlRepeatSubmitMapRoundTripsAsMap()
    {
        Map<String, Object> data = new HashMap<>();
        data.put("repeatParams", "{}");
        data.put("repeatTime", 1700000000000L);

        Object restored = deserialize(serialize(data));

        Map<?, ?> restoredMap = assertInstanceOf(Map.class, restored);
        assertEquals("{}", restoredMap.get("repeatParams"));
        assertTrue(restoredMap.get("repeatTime") instanceof Number);
        assertEquals(1700000000000L, ((Number) restoredMap.get("repeatTime")).longValue());
    }

    @Test
    void scalarCacheValuesRoundTrip()
    {
        assertEquals("hello", deserialize(serialize("hello")));
        assertEquals(3, deserialize(serialize(3)));
    }

    @Test
    void nonWhitelistedBoryClassTypeIsNotInstantiated()
    {
        Object restored = deserialize(
                "{\"@type\":\"com.bory.common.core.domain.AjaxResult\",\"code\":200,\"msg\":\"forged\"}");

        assertFalse(restored instanceof AjaxResult);
        assertInstanceOf(JSONObject.class, restored);
    }

    @Test
    void spoofedPackagePrefixClassTypeIsNotInstantiated()
    {
        Object restored = deserialize(
                "{\"@type\":\"com.boryx.SpoofedCachePayload\",\"marker\":\"forged\"}");

        assertFalse("com.boryx.SpoofedCachePayload".equals(restored.getClass().getName()));
        assertInstanceOf(JSONObject.class, restored);
    }

    @Test
    void dangerousJdkTypeIsNotInstantiated()
    {
        Object restored = deserialize("{\"@type\":\"java.lang.Runtime\"}");

        assertNotNull(restored);
        assertInstanceOf(JSONObject.class, restored);
    }
}
