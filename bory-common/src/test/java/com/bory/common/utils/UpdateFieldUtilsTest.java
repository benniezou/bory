package com.bory.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 可置空字段的更新意图识别（DEF-019）。
 *
 * 只测 {@link UpdateFieldUtils#isClearIntent(String)} 这一条三态约定：
 * null = 未提交（保持原值）、空串/纯空白 = 显式清空（落 NULL）、其他 = 正常更新。
 * 真正的落库效果（清空后库里是 NULL）由 erp-test/api/def019_clear_field_smoke.py 覆盖——
 * 那里才验证 Wrapper 置空与 trimToNull 的先后顺序没有写反。
 */
class UpdateFieldUtilsTest
{
    @Test
    @DisplayName("null 是「未提交」，不是清空意图")
    void nullIsNotClearIntent()
    {
        assertFalse(UpdateFieldUtils.isClearIntent(null));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", " ", "   ", "\t", "\n" })
    @DisplayName("空串与纯空白是清空意图")
    void blankIsClearIntent(String raw)
    {
        assertTrue(UpdateFieldUtils.isClearIntent(raw));
    }

    @ParameterizedTest
    @ValueSource(strings = { "x", "  备注  ", "0", "null" })
    @DisplayName("有内容的值不是清空意图")
    void contentIsNotClearIntent(String raw)
    {
        assertFalse(UpdateFieldUtils.isClearIntent(raw));
    }
}
