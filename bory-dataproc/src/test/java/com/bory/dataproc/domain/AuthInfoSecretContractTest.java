package com.bory.dataproc.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.annotation.Excel;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * AuthInfo 凭据出口收敛单测（Q032/BORY-12-0074）：
 * appSecret 不参与 Excel 导出、JSON 序列化只进不出、toString 不带明文。
 */
class AuthInfoSecretContractTest
{
    @Test
    @DisplayName("appSecret 无 @Excel：导出文件不再有应用Secret列")
    void appSecretNotExported() throws NoSuchFieldException
    {
        Field field = AuthInfo.class.getDeclaredField("appSecret");
        assertFalse(field.isAnnotationPresent(Excel.class), "appSecret 不允许标 @Excel 随导出外带");
    }

    @Test
    @DisplayName("appSecret JSON 只进不出（WRITE_ONLY），查询响应不泄漏")
    void appSecretWriteOnly() throws NoSuchFieldException
    {
        Field field = AuthInfo.class.getDeclaredField("appSecret");
        JsonProperty annotation = field.getAnnotation(JsonProperty.class);
        assertNotNull(annotation);
        assertTrue(annotation.access() == JsonProperty.Access.WRITE_ONLY);
    }

    @Test
    @DisplayName("toString 脱敏：无论存的是明文还是密文都不输出原值")
    void toStringMasksSecret()
    {
        AuthInfo app = new AuthInfo();
        app.setAppKey("key-1");
        app.setAppSecret("verysecret-plain");
        assertFalse(app.toString().contains("verysecret-plain"));
        assertTrue(app.toString().contains("******"));
        app.setAppSecret("ENC:bm90LXBsYWlu");
        assertFalse(app.toString().contains("bm90LXBsYWlu"));
    }
}
