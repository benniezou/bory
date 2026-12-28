package com.bory.sop;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.vo.SopReadStandardVO;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopContentSnapshotService;
import com.bory.sop.service.impl.SopMasterServiceImpl;
import com.bory.sop.service.impl.SopVersionServiceImpl;

/**
 * SOP 阅读签收员工侧只读入口守卫：
 * 候选 SQL 仅返回 ACTIVE 主档 + 当前有效版本 EFFECTIVE 的最小字段；
 * 内容快照仅对 EFFECTIVE 版本放行，非生效版本必须拒绝。
 */
class SopReadEmployeeGuardTest
{
    private static void inject(Object target, String field, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static String readStandardsSql() throws IOException
    {
        try (InputStream in = SopReadEmployeeGuardTest.class.getClassLoader()
                .getResourceAsStream("mapper/sop/SopMasterMapper.xml"))
        {
            assertNotNull(in, "SopMasterMapper.xml 缺失");
            String xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            int start = xml.indexOf("<select id=\"selectActiveEffectiveStandards\"");
            assertTrue(start >= 0, "selectActiveEffectiveStandards 缺失");
            return xml.substring(start, xml.indexOf("</select>", start));
        }
    }

    @Test
    void activeEffectiveStandardsSqlFiltersMasterAndCurrentVersion() throws IOException
    {
        String sql = readStandardsSql();
        assertTrue(sql.contains("m.is_deleted = 0"));
        assertTrue(sql.contains("m.status = 'ACTIVE'"));
        assertTrue(sql.contains("ev.id = m.current_effective_version_id"));
        assertTrue(sql.contains("ev.sop_id = m.id"));
        assertTrue(sql.contains("ev.is_deleted = 0"));
        assertTrue(sql.contains("ev.version_status = 'EFFECTIVE'"));
        assertTrue(sql.contains("AS currentEffectiveVersionId"));
        assertTrue(sql.contains("AS currentVersionNo"));
        assertTrue(!sql.contains("draft") && !sql.contains("createBy") && !sql.contains("updateBy"),
                "候选查询不得暴露草稿或审计字段");
    }

    @Test
    void masterServiceDelegatesActiveEffectiveQuery()
    {
        SopMasterMapper masterMapper = mock(SopMasterMapper.class);
        SopMasterServiceImpl service = new SopMasterServiceImpl();
        try
        {
            inject(service, "masterMapper", masterMapper);
        }
        catch (Exception e)
        {
            throw new AssertionError(e);
        }
        List<SopReadStandardVO> rows = List.of(new SopReadStandardVO());
        when(masterMapper.selectActiveEffectiveStandards()).thenReturn(rows);

        assertSame(rows, service.listActiveEffectiveStandards());
        verify(masterMapper).selectActiveEffectiveStandards();
    }

    @Test
    void effectiveSnapshotOnlyAllowsEffectiveVersion() throws Exception
    {
        SopVersionMapper versionMapper = mock(SopVersionMapper.class);
        ISopContentSnapshotService snapshotService = mock(ISopContentSnapshotService.class);
        SopVersionServiceImpl service = new SopVersionServiceImpl();
        inject(service, "versionMapper", versionMapper);
        inject(service, "snapshotService", snapshotService);

        SopVersion draft = new SopVersion();
        draft.setId(1L);
        draft.setVersionStatus("DRAFT");
        draft.setSnapshotId(9L);
        when(versionMapper.selectById(1L)).thenReturn(draft);

        assertThrows(ServiceException.class, () -> service.getEffectiveSnapshot(1L));
        verify(snapshotService, never()).getById(9L);

        SopVersion effective = new SopVersion();
        effective.setId(2L);
        effective.setVersionStatus("EFFECTIVE");
        effective.setSnapshotId(10L);
        SopContentSnapshot snapshot = new SopContentSnapshot();
        when(versionMapper.selectById(2L)).thenReturn(effective);
        when(snapshotService.getById(10L)).thenReturn(snapshot);

        assertSame(snapshot, service.getEffectiveSnapshot(2L));
        verify(snapshotService).getById(10L);
    }
}
