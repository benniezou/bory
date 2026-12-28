package com.bory.inventory.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * 库存台账对账 SQL 契约：按仓库分片过滤、无仓脏流水兜底与 MySQL 9.7 兼容写法。
 */
class InventoryReconcileMapperXmlTest
{
    private static final String XML = "src/main/resources/mapper/inventory/InventoryReconcileMapper.xml";

    @Test
    void listWarehouseIdsUsesSelectableActiveWarehouseCriteria() throws IOException
    {
        String sql = sql(statement(Files.readString(Path.of(XML)), "listWarehouseIds"));

        assertTrue(sql.contains("select s.id from gad_site s"), sql);
        assertTrue(sql.contains("s.domain_code = 'whse'"), sql);
        assertTrue(sql.contains("s.status = 'enabled'"), sql);
        assertTrue(sql.contains("s.del_flag = '0'"), sql);
        assertTrue(sql.contains("s.is_selectable <> 0"), sql);
        assertTrue(sql.contains("not (s.parent_id = 0 and s.primary_usage = 'system')"), sql);
        assertTrue(sql.contains("from gad_site_usage u"), sql);
        assertTrue(sql.contains("u.usage_code = 'warehouse'"), sql);
        assertTrue(sql.contains("u.status = 'enabled'"), sql);
        assertTrue(sql.contains("u.del_flag = '0'"), sql);
        assertTrue(sql.contains("order by s.id asc"), sql);
    }

    @Test
    void shardedQueriesFilterWarehouseAndAvoidFullOuterJoin() throws IOException
    {
        String xml = Files.readString(Path.of(XML));
        String balance = sql(statement(xml, "findBalanceDiffsByWarehouse"));
        String reversal = sql(statement(xml, "findUnbalancedReversalsByWarehouse"));
        String duplicate = sql(statement(xml, "findDuplicateLedgerEntriesByWarehouse"));

        assertFalse(balance.contains("full outer join"), "MySQL 不支持 FULL OUTER JOIN");
        assertTrue(balance.contains("b.warehouse_site_id = #{warehouseid}"), balance);
        assertTrue(balance.contains("w.warehouse_site_id = #{warehouseid}"), balance);
        assertTrue(balance.contains("t.warehouse_site_id = #{warehouseid}"), balance);
        assertEquals(4, occurrences(balance, "warehouse_site_id = #{warehouseid}"),
                "余额差异两个分支都必须带仓库分片过滤");

        assertFalse(reversal.contains("full outer join"), "MySQL 不支持 FULL OUTER JOIN");
        assertTrue(reversal.contains("r.warehouse_site_id = #{warehouseid}"), reversal);
        assertTrue(reversal.contains("o.warehouse_site_id = #{warehouseid}"), reversal);
        assertTrue(reversal.contains("not exists"), reversal);
        assertTrue(reversal.contains("r.idempotent_key = concat('reverse:', o.tx_no)"), reversal);
        assertTrue(reversal.contains("r.idempotent_key = concat('reverse_out:', o.tx_no)"), reversal);
        assertTrue(reversal.contains("红冲成本单价与原流水不一致"), "红冲对账必须核对成本单价回退: " + reversal);
        assertTrue(reversal.contains("not (rev.unit_cost <=> o.unit_cost)"), reversal);
        assertTrue(reversal.contains("红冲金额与数量×单价不一致"), "红冲对账必须核对金额与数量×单价: " + reversal);
        assertTrue(reversal.contains("round(rev.change_qty * rev.unit_cost, 2)"), reversal);

        assertFalse(duplicate.contains("full outer join"), "MySQL 不支持 FULL OUTER JOIN");
        assertEquals(4, occurrences(duplicate, "warehouse_site_id = #{warehouseid}"),
                "重复流水四个分支都必须带仓库分片过滤");
    }

    @Test
    void warehouseAnomaliesCoverNullNonPositiveAndNonActiveWarehouseRows() throws IOException
    {
        String sql = sql(statement(Files.readString(Path.of(XML)), "findWarehouseAnomalies"));

        assertTrue(sql.contains("'warehouse_anomaly' as difftype"), sql);
        assertTrue(sql.contains("from inv_transaction t"), sql);
        assertTrue(sql.contains("t.tx_time >= #{starttime}"), sql);
        assertTrue(sql.contains("t.tx_time < #{endtime}"), sql);
        assertTrue(sql.contains("t.warehouse_site_id is null"), sql);
        assertTrue(sql.contains("t.warehouse_site_id <= 0"), sql);
        assertTrue(sql.contains("union all"), sql);
        assertTrue(sql.contains("from inv_balance b"), sql);
        assertTrue(sql.contains("b.warehouse_site_id is null"), sql);
        assertTrue(sql.contains("b.warehouse_site_id <= 0"), sql);
        assertTrue(sql.contains("余额仓库维度异常"), sql);
        assertTrue(sql.contains("not exists"), sql);
        assertTrue(sql.contains("from gad_site s"), sql);
        assertTrue(sql.contains("s.domain_code = 'whse'"), sql);
        assertTrue(sql.contains("s.status = 'enabled'"), sql);
        assertTrue(sql.contains("s.del_flag = '0'"), sql);
        assertTrue(sql.contains("s.is_selectable <> 0"), sql);
        assertTrue(sql.contains("not (s.parent_id = 0 and s.primary_usage = 'system')"), sql);
        assertTrue(sql.contains("from gad_site_usage u"), sql);
        assertTrue(sql.contains("u.usage_code = 'warehouse'"), sql);
        assertTrue(sql.contains("u.status = 'enabled'"), sql);
        assertTrue(sql.contains("u.del_flag = '0'"), sql);
    }

    private static String statement(String xml, String id)
    {
        Matcher matcher = Pattern.compile("<select\\s+id=\"" + id + "\"[\\s\\S]*?</select>").matcher(xml);
        assertTrue(matcher.find(), "未找到语句 " + id);
        return matcher.group();
    }

    private static String sql(String fragment)
    {
        return fragment.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    private static int occurrences(String text, String token)
    {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0)
        {
            count++;
            index += token.length();
        }
        return count;
    }
}
