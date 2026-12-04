package com.bory.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 重复提交防护的策略判定（DEF-006）。
 *
 * <p>只测「哪些请求需要做防重判定」。真正的拦截效果（同一份报文 5 秒内第二次必须拿到 429）
 * 由 erp-test/api/def006_repeat_submit_smoke.py 覆盖——那里才能验证拦截器确实注册了、
 * Redis 窗口确实生效了。</p>
 */
class RepeatSubmitUtilsTest
{
    @Test
    @DisplayName("方法上有注解：读方法也要保护")
    void annotatedAlwaysProtected()
    {
        assertTrue(RepeatSubmitUtils.isProtectRequired("GET", null, true));
        assertTrue(RepeatSubmitUtils.isProtectRequired("POST", null, true));
    }

    @Test
    @DisplayName("无注解 + 写方法 + 头为 true：需要保护")
    void headerMarksWriteMethod()
    {
        assertTrue(RepeatSubmitUtils.isProtectRequired("POST", "true", false));
        assertTrue(RepeatSubmitUtils.isProtectRequired("put", "TRUE", false));
        assertTrue(RepeatSubmitUtils.isProtectRequired("DELETE", "  true  ", false));
        assertTrue(RepeatSubmitUtils.isProtectRequired("PATCH", "True", false));
    }

    @Test
    @DisplayName("无注解 + 头不是 true：退回仅注解生效，不拦")
    void headerCannotDisableAnnotation()
    {
        assertFalse(RepeatSubmitUtils.isProtectRequired("POST", "false", false));
        assertFalse(RepeatSubmitUtils.isProtectRequired("POST", "", false));
        assertFalse(RepeatSubmitUtils.isProtectRequired("POST", null, false));
    }

    @Test
    @DisplayName("读方法不受请求头影响")
    void readMethodNeverMarked()
    {
        assertFalse(RepeatSubmitUtils.isProtectRequired("GET", "true", false));
        assertFalse(RepeatSubmitUtils.isProtectRequired("HEAD", "true", false));
        assertFalse(RepeatSubmitUtils.isClientMarked("GET", "true"));
    }

    @Test
    @DisplayName("写方法判定：大小写不敏感，null 安全")
    void writeMethodDetection()
    {
        assertTrue(RepeatSubmitUtils.isWriteMethod("post"));
        assertTrue(RepeatSubmitUtils.isWriteMethod("Put"));
        assertTrue(RepeatSubmitUtils.isWriteMethod("DELETE"));
        assertTrue(RepeatSubmitUtils.isWriteMethod("patch"));
        assertFalse(RepeatSubmitUtils.isWriteMethod("GET"));
        assertFalse(RepeatSubmitUtils.isWriteMethod(null));
    }
}
