package com.bory.inventory.mapper;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Locale;

import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;

/**
 * 对账审计查询 SQL 契约：按窗口类型取最新一条，含报告快照字段。
 */
class ReconcileAuditMapperContractTest
{
    @Test
    void selectLatestOrdersByDateDescAndLimitsOne() throws Exception
    {
        Method method = ReconcileAuditMapper.class.getMethod("selectLatest", String.class);
        Select select = method.getAnnotation(Select.class);
        assertNotNull(select, "selectLatest 必须使用 @Select 声明查询");

        String sql = String.join(" ", select.value()).replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        assertTrue(sql.contains("from erp_reconcile_audit"), sql);
        assertTrue(sql.contains("where window_type = #{windowtype}"), sql);
        assertTrue(sql.contains("report_json"), sql);
        assertTrue(sql.contains("order by reconcile_date desc"), sql);
        assertTrue(sql.contains("limit 1"), sql);
    }
}
