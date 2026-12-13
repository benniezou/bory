package com.bory.common.core.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;

/**
 * BORY-12-0365：导出分页必须绕开拦截器全局 500 行上限，
 * 否则 50001 行探针被夹回 500，超限校验成为死逻辑、导出静默缺行。
 */
class BaseControllerExportTest
{
    /** 暴露 protected 成员的最小实现 */
    private static class ExportController extends BaseController
    {
        <T> Page<T> exportPage()
        {
            return startExport();
        }

        void verify(List<?> list)
        {
            checkExportRows(list, "测试表");
        }
    }

    @Test
    void startExportOverridesGlobalPageLimitWithExportWindow()
    {
        ExportController controller = new ExportController();
        Page<Object> page = controller.exportPage();
        assertEquals(1L, page.getCurrent());
        assertEquals(50001L, page.getSize());
        assertEquals(Long.valueOf(50001L), page.maxLimit(),
                "导出页必须显式携带 Page 级 maxLimit，才能压过拦截器全局 500 行夹取");
        assertFalse(page.searchCount());
    }

    @Test
    void startExportTracksConfiguredExportMaxRows()
    {
        ExportController controller = new ExportController();
        controller.setExportMaxRows(7);
        Page<Object> page = controller.exportPage();
        assertEquals(8L, page.getSize());
        assertEquals(Long.valueOf(8L), page.maxLimit());
    }

    @Test
    void checkExportRowsRejectsOnlyAboveLimit()
    {
        ExportController controller = new ExportController();
        controller.setExportMaxRows(2);
        controller.verify(Collections.nCopies(2, null));
        controller.verify(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> controller.verify(Collections.nCopies(3, null)));
        assertTrue(ex.getMessage().contains("超过单次导出上限 2 行"));
    }

    @Test
    void defaultExportWindowMatchesMaxExportRows()
    {
        Page<Object> page = new ExportController().exportPage();
        assertEquals((long) BaseController.MAX_EXPORT_ROWS + 1L, page.getSize());
        assertEquals(Long.valueOf((long) BaseController.MAX_EXPORT_ROWS + 1L), page.maxLimit());
    }
}
