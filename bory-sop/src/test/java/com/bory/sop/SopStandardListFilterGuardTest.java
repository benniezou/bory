package com.bory.sop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.annotation.TableField;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.vo.SopStandardVO;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.service.impl.SopMasterServiceImpl;

import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * FE-01 标准列表筛选与 VO 补齐守卫：
 * selectStandardPage 必须携带 versionStatus（当前最新版本=未删除最大 version_seq 口径）
 * 与生效时间区间相交谓词（I2 左闭右开，NULL 端点开区间），并透出主档 update_by/update_time；
 * 过滤字段为 @TableField(exist=false) 查询参数，不落 sop_master 表列（26 表冻结外零新增）。
 */
class SopStandardListFilterGuardTest
{
    private SopMasterMapper masterMapper;
    private SopMasterServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopMaster.class);
        masterMapper = mock(SopMasterMapper.class);
        service = new SopMasterServiceImpl();
        inject(service, "masterMapper", masterMapper);
    }

    private static void inject(Object target, String field, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static String standardPageSql() throws IOException
    {
        try (InputStream in = SopStandardListFilterGuardTest.class.getClassLoader()
                .getResourceAsStream("mapper/sop/SopMasterMapper.xml"))
        {
            assertNotNull(in, "SopMasterMapper.xml 缺失");
            String xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            int start = xml.indexOf("<select id=\"selectStandardPage\"");
            assertTrue(start >= 0, "selectStandardPage 缺失");
            return xml.substring(start, xml.indexOf("</select>", start));
        }
    }

    @Test
    void versionStatusFilterTargetsLatestUndeletedVersion() throws IOException
    {
        String sql = standardPageSql();
        assertTrue(sql.contains("query.versionStatus"), "缺 versionStatus 过滤参数");
        // 当前最新版本口径：未删除行内最大 version_seq（join 已有 ev/dr 指针不可复用，须子查询）
        assertTrue(sql.contains("MAX(lv2.version_seq)"));
        assertTrue(sql.contains("lv.is_deleted = 0"), "最新版本子查询必须带逻辑删除口径");
        assertTrue(sql.contains("lv2.is_deleted = 0"), "MAX 子查询同样排除逻辑删除行");
        assertTrue(sql.contains("lv.version_status = #{query.versionStatus}"));
        // 主档逻辑删除口径保持
        assertTrue(sql.contains("m.is_deleted = 0"));
    }

    @Test
    void effectiveTimeRangeUsesLeftClosedRightOpenIntersection() throws IOException
    {
        String sql = standardPageSql();
        assertTrue(sql.contains("query.effectiveFrom"));
        assertTrue(sql.contains("query.effectiveTo"));
        // I2 相交语义（[eff, exp) vs [from, to)）：expire &gt; from / effective &lt; to，NULL 端点=开区间
        assertTrue(sql.contains("lv.expire_time IS NULL OR lv.expire_time &gt; #{query.effectiveFrom}"));
        assertTrue(sql.contains("lv.effective_time IS NULL OR lv.effective_time &lt; #{query.effectiveTo}"));
    }

    @Test
    void voExposesAuditUpdateColumns() throws Exception
    {
        assertNotNull(SopStandardVO.class.getMethod("getUpdateBy"));
        assertNotNull(SopStandardVO.class.getMethod("getUpdateTime"));
        String sql = standardPageSql();
        assertTrue(sql.contains("m.update_by AS updateBy"));
        assertTrue(sql.contains("m.update_time AS updateTime"));
    }

    @Test
    void filterFieldsAreTransientQueryParams() throws Exception
    {
        for (String name : List.of("versionStatus", "effectiveFrom", "effectiveTo"))
        {
            Field f = SopMaster.class.getDeclaredField(name);
            TableField ann = f.getAnnotation(TableField.class);
            assertNotNull(ann, name + " 必须标 @TableField(exist=false) 防止 MP 当作表列");
            assertFalse(ann.exist(), name + " 不得映射 sop_master 表列（26 表冻结外）");
        }
    }

    @Test
    void pagePassesFilterQueryThroughToMapper()
    {
        SopMaster query = new SopMaster();
        query.setVersionStatus("DRAFT");
        query.setEffectiveFrom("2026-12-01 00:00:00");
        query.setEffectiveTo("2026-12-31 00:00:00");
        when(masterMapper.selectStandardPage(any(), eq(query))).thenReturn(List.of());
        IPage<SopStandardVO> page = service.page(query, 1, 10);
        assertEquals(0L, page.getTotal());
        assertTrue(page.getRecords().isEmpty());
        verify(masterMapper).selectStandardPage(any(Page.class), eq(query));
    }
}
