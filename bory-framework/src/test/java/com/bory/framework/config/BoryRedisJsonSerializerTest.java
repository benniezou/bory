package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.bory.common.core.domain.entity.DictData;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;

/**
 * fastjson2迁移 B3-pre：Jackson 侧 Redis 序列化契约。
 * 判据对齐 START-06-03（显式白名单、拒绝任意类）与 §3.3（password/authorities 不落缓存）。
 */
class BoryRedisJsonSerializerTest
{
    private final BoryRedisJsonSerializer serializer = new BoryRedisJsonSerializer();

    private String serialize(Object value)
    {
        return new String(serializer.serialize(value), StandardCharsets.UTF_8);
    }

    @Test
    void loginUserRoundTripAndPasswordNeverSerialized()
    {
        User user = new User();
        user.setUserId(1234567890123456789L);
        user.setDeptId(100L);
        user.setUserName("admin");
        user.setPassword("SENTINEL_plain_password");
        Set<String> permissions = new LinkedHashSet<>(List.of("admin", "*:*:*"));
        LoginUser loginUser = new LoginUser(1234567890123456789L, 100L, user, permissions);
        loginUser.setToken("session-token");

        String json = serialize(loginUser);
        assertFalse(json.contains("SENTINEL_plain_password"), "password 明文写入缓存: " + json);
        assertFalse(json.contains("\"password\""), "LoginUser.getPassword 未走 @JsonIgnore: " + json);

        LoginUser restored = assertInstanceOf(LoginUser.class, serializer.deserialize(json.getBytes(StandardCharsets.UTF_8)));
        assertEquals(1234567890123456789L, restored.getUserId());
        assertEquals("session-token", restored.getToken());
        assertEquals(permissions, restored.getPermissions());
        assertEquals("admin", restored.getUser().getUserName());
        // userId 字段级 ToStringSerializer：字符串落缓存、Long 回读，与现网口径一致
        assertTrue(json.contains("\"userId\":\"1234567890123456789\""), "主键未按字符串落缓存: " + json);
        assertEquals(1234567890123456789L, restored.getUser().getUserId());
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

        byte[] bytes = serializer.serialize(datas);
        List<?> restored = assertInstanceOf(List.class, serializer.deserialize(bytes));
        assertEquals(1, restored.size());
        DictData item = assertInstanceOf(DictData.class, restored.get(0));
        assertEquals("sys_user_sex", item.getDictType());
        assertEquals(1L, item.getDictCode());
    }

    @Test
    void scalarAndMapRoundTrip()
    {
        assertEquals("abc", serializer.deserialize(serializer.serialize("abc")));
        assertEquals(5, serializer.deserialize(serializer.serialize(5)));

        Map<String, Object> paramsMap = new LinkedHashMap<>();
        paramsMap.put("nowParams", "a=1");
        paramsMap.put("lastParams", "a=2");
        Object restored = serializer.deserialize(serializer.serialize(paramsMap));
        Map<?, ?> map = assertInstanceOf(Map.class, restored);
        assertEquals("a=1", map.get("nowParams"));
    }

    @Test
    void nonWhitelistedTypeIdRejected()
    {
        String evil = "{\"@type\":\"javax.script.ScriptEngineManager\"}";
        assertThrows(Exception.class, () -> serializer.deserialize(evil.getBytes(StandardCharsets.UTF_8)),
                "白名单外 @type 必须拒绝（START-06-03 收敛不放回包前缀）");

        String gadget = "{\"@type\":\"com.bory.common.core.domain.entity.Role\"}";
        assertThrows(Exception.class, () -> serializer.deserialize(gadget.getBytes(StandardCharsets.UTF_8)),
                "com.bory 包前缀内但不在显式白名单的类同样要拒");
    }

    @Test
    void emptyAndNullBytes()
    {
        assertEquals(0, serializer.serialize(null).length);
        org.junit.jupiter.api.Assertions.assertNull(serializer.deserialize(new byte[0]));
    }

    /**
     * 契约金丝雀：`List.of/Set.of` 不可变集合的类型 id（java.util.ImmutableCollections$…）不在
     * 白名单，写出后必拒读。主仓现网无调用点把不可变集合直接进缓存（2026-12-24 盘点），
     * 若将来出现，正确做法是调用方换可变集合——而不是放宽白名单。
     */
    @Test
    void immutableCollectionsAreExplicitlyRejectedNotSilentlyCorrupted()
    {
        byte[] bytes = serializer.serialize(Set.of("a"));
        assertThrows(org.springframework.data.redis.serializer.SerializationException.class,
                () -> serializer.deserialize(bytes));
    }
}
