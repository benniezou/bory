package com.bory.gad.vendor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.domain.Vendor;
import com.bory.gad.vendor.domain.VendorHistory;
import com.bory.gad.vendor.domain.VendorStatusHistory;
import com.bory.gad.vendor.dto.VendorHistoryPageQuery;
import com.bory.gad.vendor.mapper.VendorAttachmentMapper;
import com.bory.gad.vendor.mapper.VendorContractRefMapper;
import com.bory.gad.vendor.mapper.VendorHistoryMapper;
import com.bory.gad.vendor.mapper.VendorLocationMapper;
import com.bory.gad.vendor.mapper.VendorMapper;
import com.bory.gad.vendor.mapper.VendorStatusHistoryMapper;
import com.bory.gad.vendor.service.impl.VendorActionCheckService;
import com.bory.gad.vendor.service.impl.VendorQueryServiceImpl;
import com.bory.gad.vendor.vo.VendorHistoryPageVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 服务商历史流水的游标（seek）分页（B-03）。
 * <p>
 * 这两张表是全仓唯一还在用 {@code LIMIT ? OFFSET ?} 翻的流水表：OFFSET 越大，被跳过但仍被读取
 * 的行越多，而历史页恰恰是"一直翻到底"的视图。原先 DTO 只把超限做成报错（"请缩小时间范围"），
 * 并没有给出续翻的入口，等于把深翻页彻底封死。本轮补上游标：响应带 {@code nextCursor}，
 * 下一页原样回传即可。
 * </p>
 * <p>
 * 判据分两层：行为层确认「有游标就必须走 seek 查询、一次都不发 OFFSET 查询」；
 * 文本层确认游标 SQL 的比较键与 {@code ORDER BY operated_at DESC, id DESC} 同向且不含 OFFSET
 * ——排序键写反（比如 {@code operated_at >}）在空表上照样"通过"，只有读 SQL 才拦得住。
 * </p>
 *
 * @author bory
 */
class VendorHistoryKeysetPageTest
{
    private static final LocalDateTime CURSOR_TIME = LocalDateTime.of(2026, 12, 20, 10, 15, 30);

    private static final long CURSOR_ID = 9_0000_0000_0000_0555L;

    private VendorMapper providerMapper;

    private VendorHistoryMapper historyMapper;

    private VendorStatusHistoryMapper statusHistoryMapper;

    private VendorQueryServiceImpl service;

    @BeforeEach
    void setUp()
    {
        providerMapper = mock(VendorMapper.class);
        historyMapper = mock(VendorHistoryMapper.class);
        statusHistoryMapper = mock(VendorStatusHistoryMapper.class);
        service = new VendorQueryServiceImpl(
                providerMapper,
                mock(VendorLocationMapper.class),
                mock(VendorAttachmentMapper.class),
                mock(VendorContractRefMapper.class),
                historyMapper,
                statusHistoryMapper,
                mock(VendorActionCheckService.class),
                mock(ObjectProvider.class),
                mock(ObjectProvider.class),
                mock(ObjectProvider.class),
                mock(ObjectProvider.class));

        Vendor vendor = new Vendor();
        vendor.setId(7L);
        when(providerMapper.selectAccessibleById(7L)).thenReturn(vendor);
    }

    @Test
    void cursorPageUsesSeekQueryAndNeverOffset()
    {
        VendorHistory older = operationRow(500L, CURSOR_TIME.minusMinutes(3));
        when(historyMapper.selectCursorPageByVendorId(7L, CURSOR_TIME, CURSOR_ID, 20))
                .thenReturn(List.of(older));
        when(historyMapper.countByVendorId(7L)).thenReturn(1234L);

        VendorHistoryPageVO<?> page = service.pageOperationHistory(7L,
                new VendorHistoryPageQuery(2L, 20L, VendorHistoryPageQuery.encodeCursor(CURSOR_TIME, CURSOR_ID)));

        verify(historyMapper).selectCursorPageByVendorId(7L, CURSOR_TIME, CURSOR_ID, 20);
        verify(historyMapper, never()).selectPageByVendorId(anyLong(), anyLong(), anyInt());
        assertEquals(1234L, page.getTotal());
        assertEquals(VendorHistoryPageQuery.encodeCursor(older.getOperatedAt(), older.getId()),
                page.getNextCursor(), "nextCursor 必须是本页末行的排序键");
    }

    @Test
    void firstPageStillUsesOffsetAndIssuesCursor()
    {
        VendorHistory head = operationRow(900L, CURSOR_TIME);
        VendorHistory tail = operationRow(880L, CURSOR_TIME.minusSeconds(1));
        when(historyMapper.selectPageByVendorId(7L, 0L, 20)).thenReturn(List.of(head, tail));
        when(historyMapper.countByVendorId(7L)).thenReturn(2L);

        VendorHistoryPageVO<?> page = service.pageOperationHistory(7L, new VendorHistoryPageQuery(1L, 20L));

        verify(historyMapper).selectPageByVendorId(7L, 0L, 20);
        verify(historyMapper, never())
                .selectCursorPageByVendorId(anyLong(), any(), any(), anyInt());
        assertEquals(VendorHistoryPageQuery.encodeCursor(tail.getOperatedAt(), tail.getId()),
                page.getNextCursor());
    }

    @Test
    void emptyPageEndsTheCursorChain()
    {
        when(historyMapper.selectCursorPageByVendorId(7L, CURSOR_TIME, CURSOR_ID, 20))
                .thenReturn(List.of());
        when(historyMapper.countByVendorId(7L)).thenReturn(0L);

        VendorHistoryPageVO<?> page = service.pageOperationHistory(7L,
                new VendorHistoryPageQuery(3L, 20L, VendorHistoryPageQuery.encodeCursor(CURSOR_TIME, CURSOR_ID)));

        assertNull(page.getNextCursor(), "取空必须终止游标链，否则客户端会原地打转");
    }

    @Test
    void statusHistoryHasTheSameRouting()
    {
        VendorStatusHistory row = new VendorStatusHistory();
        row.setId(410L);
        row.setOperatedAt(CURSOR_TIME.minusHours(2));
        row.setFromStatus("DRAFT");
        row.setToStatus("ACTIVE");
        when(statusHistoryMapper.selectCursorPageByVendorId(7L, CURSOR_TIME, CURSOR_ID, 5))
                .thenReturn(List.of(row));
        when(statusHistoryMapper.countByVendorId(7L)).thenReturn(40L);

        VendorHistoryPageVO<?> page = service.pageStatusHistory(7L,
                new VendorHistoryPageQuery(9L, 5L, VendorHistoryPageQuery.encodeCursor(CURSOR_TIME, CURSOR_ID)));

        verify(statusHistoryMapper).selectCursorPageByVendorId(7L, CURSOR_TIME, CURSOR_ID, 5);
        verify(statusHistoryMapper, never()).selectPageByVendorId(anyLong(), anyLong(), anyInt());
        assertEquals(1, page.getRecords().size());
        assertEquals(VendorHistoryPageQuery.encodeCursor(row.getOperatedAt(), row.getId()),
                page.getNextCursor());
    }

    /** 非法游标要拒绝，不能退回第一页：退回会让客户端"翻不到底"却看不出原因。 */
    @Test
    void malformedCursorIsRejectedWithoutQuerying()
    {
        for (String bad : List.of("not-a-cursor", "2026-12-20T10:15:30_", "_555",
                "2026-12-20 10:15:30_555", "2026-13-45T99:99:99_555"))
        {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.pageOperationHistory(7L, new VendorHistoryPageQuery(2L, 20L, bad)),
                    bad + " 不应被当成合法游标");
            assertTrue(ex.getMessage().contains("游标"), bad + " → " + ex.getMessage());
        }
        verifyNoInteractions(historyMapper);
    }

    /** 越界页码仍受原有上限保护，且提示指向 cursor 而不是让人缩小范围。 */
    @Test
    void oversizedOffsetPointsToCursor()
    {
        VendorHistoryPageQuery query = new VendorHistoryPageQuery(
                VendorHistoryPageQuery.MAX_OFFSET + 1L, 20L, null);
        ServiceException ex = assertThrows(ServiceException.class, query::resolveOffset);
        assertTrue(ex.getMessage().contains("cursor"), ex.getMessage());

        // 带游标时页码不参与取数，超限页码不再报错——这正是深翻页的出口
        query.setCursor(VendorHistoryPageQuery.encodeCursor(CURSOR_TIME, CURSOR_ID));
        assertTrue(query.hasCursor());
        assertEquals(CURSOR_ID, query.resolveCursor().id());
        assertEquals(CURSOR_TIME, query.resolveCursor().operatedAt());
    }

    /** 游标 SQL 必须与旧查询同序、同前缀，且不含 OFFSET。 */
    @Test
    void cursorSqlIsKeysetAndMatchesTheOrdering() throws IOException
    {
        Path repo = repoRoot();
        List<String> files = List.of(
                "bory-gad/src/main/java/com/bory/gad/vendor/mapper/VendorHistoryMapper.java",
                "bory-gad/src/main/java/com/bory/gad/vendor/mapper/VendorStatusHistoryMapper.java");
        int checked = 0;
        for (String rel : files)
        {
            String text = Files.readString(repo.resolve(rel));
            for (String variant : List.of("selectCursorPageByVendorId", "selectPageByVendorId"))
            {
                int at = text.indexOf(variant + "(");
                assertTrue(at > 0, rel + " 里找不到方法 " + variant + "，本用例将空转通过");
                String sql = text.substring(text.lastIndexOf("@Select(", at), at);
                assertTrue(sql.contains("ORDER BY operated_at DESC, id DESC"),
                        rel + "#" + variant + " 排序键必须一致，否则游标会漏行/重行");
                assertTrue(sql.contains("service_provider_id = #{providerId}"),
                        rel + "#" + variant + " 少了归属前缀，游标会跨服务商串页");
                if (variant.startsWith("selectCursor"))
                {
                    assertTrue(sql.contains("operated_at < #{cursorTime}"),
                            rel + " 游标比较方向须与 DESC 同向：" + sql);
                    assertTrue(sql.contains("id < #{cursorId}"),
                            rel + " 同一毫秒内必须有 id 兜底，否则重复读同一行");
                    assertFalse(sql.contains("OFFSET"), rel + " 游标查询不该再出现 OFFSET：" + sql);
                    assertTrue(sql.contains("LIMIT #{limit}"), rel + " 游标查询仍须有上限");
                }
                checked++;
            }
        }
        assertTrue(checked >= 4, "只核对到 " + checked + " 段 SQL，采集范围异常");
    }

    /** 键集谓词依赖 (service_provider_id, operated_at) 复合索引，缺了就是全表扫。 */
    @Test
    void providerTimeIndexIsDeclaredForBothFlowTables() throws IOException
    {
        Path ddl = repoRoot().resolve("sql/migration/20261216_gad_schema_and_dicts.sql");
        assertTrue(Files.isRegularFile(ddl), "建表脚本不在预期位置：" + ddl);
        String text = Files.readString(ddl);
        assertTrue(text.contains("KEY idx_gad_sp_history_provider_time (service_provider_id, operated_at)"),
                "操作历史缺少 (service_provider_id, operated_at) 索引，游标谓词无法走 range scan");
        assertTrue(text.contains("idx_gad_sp_status_provider_time (service_provider_id, operated_at)"),
                "状态历史缺少 (service_provider_id, operated_at) 索引");
    }

    private VendorHistory operationRow(Long id, LocalDateTime operatedAt)
    {
        VendorHistory row = new VendorHistory();
        row.setId(id);
        row.setVendorId(7L);
        row.setOperationCode("UPDATE");
        row.setOperatedAt(operatedAt);
        return row;
    }

    private Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 4 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve("bory-gad/src/main/java")))
            {
                return dir;
            }
        }
        throw new IllegalStateException("未找到仓库根目录（自 " + System.getProperty("user.dir") + " 向上找）");
    }
}
