package com.bory.gad.report.catalog;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.domain.ReportDefinitionVersion;
import com.bory.gad.report.catalog.dto.ReportDefinitionVersionQuery;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.catalog.mapper.ReportDefinitionVersionMapper;
import com.bory.gad.report.catalog.service.impl.ReportDefinitionVersionServiceImpl;
import com.bory.gad.report.catalog.service.impl.ReportDefinitionVersionTxService;
import com.bory.gad.report.catalog.vo.ReportDefinitionVersionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表版本历史守卫：仅 upsert 当前版本快照/追加新版本快照（append-only，不提供删除）、
 * (report_id, version_no) 冲突翻译、历史查询按报表定义公司范围隔离、只读接口。
 */
class ReportDefinitionVersionGuardTest extends ReportGuardTestBase {

    private ReportDefinitionVersionMapper versionMapper;
    private ReportDefinitionMapper definitionMapper;
    private ReportDefinitionVersionTxService txService;
    private ReportDefinitionVersionServiceImpl service;

    @BeforeEach
    void setUp() {
        versionMapper = mock(ReportDefinitionVersionMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        txService = new ReportDefinitionVersionTxService(versionMapper);
        service = new ReportDefinitionVersionServiceImpl(versionMapper, definitionMapper);
        when(versionMapper.insert(any(ReportDefinitionVersion.class))).thenAnswer(invocation -> {
            ReportDefinitionVersion entity = invocation.getArgument(0);
            entity.setId(900L);
            return 1;
        });
        when(versionMapper.update(isNull(), any())).thenReturn(1);
        when(definitionMapper.selectById(50L)).thenReturn(definition(50L, 1L));
    }

    private static ReportDefinition definition(long id, Long companyId) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(id);
        definition.setCompanyId(companyId);
        definition.setReportCode("RPT_SALES_SUMMARY");
        definition.setReportName("销售汇总报表");
        return definition;
    }

    private static ReportDefinitionVersion version(long id, long reportId, int versionNo) {
        ReportDefinitionVersion version = new ReportDefinitionVersion();
        version.setId(id);
        version.setReportId(reportId);
        version.setVersionNo(versionNo);
        version.setReportConfig("{\"layout\":\"grid\"}");
        version.setParameterConfig("{\"period\":\"month\"}");
        version.setDatasetId(300L);
        version.setChangeReason("首次发布");
        version.setPublishedBy(2L);
        version.setPublishedAt(LocalDateTime.of(2026, 12, 17, 10, 0, 0));
        version.setCreatedBy(2L);
        version.setCreatedAt(LocalDateTime.of(2026, 12, 17, 9, 0, 0));
        return version;
    }

    // ------------------------------------------------------------ 快照写入（TxService）

    @Test
    void upsertSnapshot_missingRow_insertsSnapshotWithPublisher() {
        when(versionMapper.selectOne(any())).thenReturn(null);
        LocalDateTime publishedAt = LocalDateTime.of(2026, 12, 17, 10, 0, 0);
        Long id = txService.upsertSnapshot(50L, 1, "{\"layout\":\"grid\"}", "{\"p\":1}", 300L,
                "发布", 2L, publishedAt, 2L);
        assertEquals(900L, id);
        ArgumentCaptor<ReportDefinitionVersion> captor =
                ArgumentCaptor.forClass(ReportDefinitionVersion.class);
        verify(versionMapper).insert(captor.capture());
        ReportDefinitionVersion saved = captor.getValue();
        assertEquals(50L, saved.getReportId());
        assertEquals(1, saved.getVersionNo());
        assertEquals("{\"layout\":\"grid\"}", saved.getReportConfig());
        assertEquals("{\"p\":1}", saved.getParameterConfig());
        assertEquals(300L, saved.getDatasetId());
        assertEquals("发布", saved.getChangeReason());
        assertEquals(2L, saved.getPublishedBy());
        assertEquals(publishedAt, saved.getPublishedAt());
        assertEquals(2L, saved.getCreatedBy());
    }

    @Test
    void upsertSnapshot_blankConfig_defaultsEmptyObject() {
        when(versionMapper.selectOne(any())).thenReturn(null);
        txService.upsertSnapshot(50L, 1, "  ", null, null, "发布", 2L, LocalDateTime.now(), 2L);
        ArgumentCaptor<ReportDefinitionVersion> captor =
                ArgumentCaptor.forClass(ReportDefinitionVersion.class);
        verify(versionMapper).insert(captor.capture());
        assertEquals("{}", captor.getValue().getReportConfig());
    }

    @Test
    void upsertSnapshot_existingRow_updatesCurrentVersionOnly() {
        when(versionMapper.selectOne(any())).thenReturn(version(901L, 50L, 1));
        Long id = txService.upsertSnapshot(50L, 1, "{\"layout\":\"card\"}", null, 301L, "重新发布",
                5L, LocalDateTime.now(), 5L);
        assertEquals(901L, id);
        verify(versionMapper, never()).insert(any(ReportDefinitionVersion.class));
        ArgumentCaptor<Wrapper<ReportDefinitionVersion>> captor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(versionMapper).update(isNull(), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("report_id"), "刷新快照必须按 report_id 限定：" + sql);
        assertTrue(sql.contains("version_no"), "刷新快照必须按 version_no 限定：" + sql);
    }

    @Test
    void upsertSnapshot_existingUpdateCasZero_throwsConflict() {
        when(versionMapper.selectOne(any())).thenReturn(version(901L, 50L, 1));
        when(versionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.upsertSnapshot(50L, 1, "{}", null, null, "发布", 2L,
                        LocalDateTime.now(), 2L));
        assertEquals("报表版本历史已被他人修改或删除，请刷新后重试", ex.getMessage());
    }

    @Test
    void upsertSnapshot_insertDuplicateKey_translates() {
        when(versionMapper.selectOne(any())).thenReturn(null);
        when(versionMapper.insert(any(ReportDefinitionVersion.class)))
                .thenThrow(new DuplicateKeyException("uk_report_version"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.upsertSnapshot(50L, 1, "{}", null, null, "发布", 2L,
                        LocalDateTime.now(), 2L));
        assertEquals("报表定义版本保存冲突，请重试", ex.getMessage());
    }

    @Test
    void insertSnapshot_success_returnsGeneratedId() {
        ReportDefinitionVersion snapshot = version(0L, 50L, 2);
        assertEquals(900L, txService.insertSnapshot(snapshot));
        verify(versionMapper).insert(snapshot);
    }

    @Test
    void insertSnapshot_duplicateKey_translatesVersionNo() {
        when(versionMapper.insert(any(ReportDefinitionVersion.class)))
                .thenThrow(new DuplicateKeyException("uk_report_version"));
        ReportDefinitionVersion snapshot = version(0L, 50L, 2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.insertSnapshot(snapshot));
        assertEquals("报表定义版本 2 已存在", ex.getMessage());
    }

    // ------------------------------------------------------------ 查询（只读服务）

    @Test
    void page_nullQuery_throws() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", ex.getMessage());
    }

    @Test
    void page_missingCompany_throws() {
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setReportId(50L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("缺少公司ID", ex.getMessage());
    }

    @Test
    void page_missingReportId_throws() {
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setCompanyId(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("报表ID不能为空", ex.getMessage());
    }

    @Test
    void page_missingDefinition_throws() {
        when(definitionMapper.selectById(50L)).thenReturn(null);
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setCompanyId(1L);
        query.setReportId(50L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
    }

    @Test
    void page_otherCompanyDefinition_throws() {
        when(definitionMapper.selectById(50L)).thenReturn(definition(50L, 2L));
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setCompanyId(1L);
        query.setReportId(50L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
    }

    @Test
    void page_nonPositiveVersionNo_throws() {
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setCompanyId(1L);
        query.setReportId(50L);
        query.setVersionNo(0);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("版本号必须为正整数", ex.getMessage());
    }

    @Test
    void page_success_mapsVersionsAndAppliesVersionFilter() {
        Page<ReportDefinitionVersion> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(version(901L, 50L, 2)));
        when(versionMapper.selectPage(any(), any())).thenReturn(page);
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setCompanyId(1L);
        query.setReportId(50L);
        query.setVersionNo(2);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        ReportDefinitionVersionVO vo = result.getRecords().get(0);
        assertEquals("901", vo.getId());
        assertEquals("50", vo.getReportId());
        assertEquals(2, vo.getVersionNo());
        assertEquals("{\"layout\":\"grid\"}", vo.getReportConfig());
        assertEquals("{\"period\":\"month\"}", vo.getParameterConfig());
        assertEquals("300", vo.getDatasetId());
        assertEquals("首次发布", vo.getChangeReason());
        assertEquals("2", vo.getPublishedBy());
        assertEquals("2", vo.getCreatedBy());
        ArgumentCaptor<Wrapper<ReportDefinitionVersion>> captor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(versionMapper).selectPage(any(), captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("version_no"));
    }

    @Test
    void page_nullMapperResult_returnsEmptyPage() {
        when(versionMapper.selectPage(any(), any())).thenReturn(null);
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setCompanyId(1L);
        query.setReportId(50L);
        var result = service.page(query);
        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void page_groupDefinition_visibleToCompany() {
        when(definitionMapper.selectById(50L)).thenReturn(definition(50L, null));
        Page<ReportDefinitionVersion> page = new Page<>(1, 10, 0);
        page.setRecords(List.of());
        when(versionMapper.selectPage(any(), any())).thenReturn(page);
        ReportDefinitionVersionQuery query = new ReportDefinitionVersionQuery();
        query.setCompanyId(1L);
        query.setReportId(50L);
        assertEquals(0, service.page(query).getRecords().size());
    }

    @Test
    void detail_success_mapsFields() {
        when(versionMapper.selectById(901L)).thenReturn(version(901L, 50L, 2));
        ReportDefinitionVersionVO vo = service.detail(1L, 901L);
        assertEquals("901", vo.getId());
        assertEquals("50", vo.getReportId());
        assertEquals(2, vo.getVersionNo());
        assertEquals("首次发布", vo.getChangeReason());
    }

    @Test
    void detail_missingVersion_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 901L));
        assertEquals("报表版本记录不存在或无权访问", ex.getMessage());
    }

    @Test
    void detail_missingDefinition_throwsVersionHidden() {
        when(versionMapper.selectById(901L)).thenReturn(version(901L, 50L, 2));
        when(definitionMapper.selectById(50L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 901L));
        assertEquals("报表版本记录不存在或无权访问", ex.getMessage());
    }

    @Test
    void detail_otherCompanyDefinition_throwsVersionHidden() {
        when(versionMapper.selectById(901L)).thenReturn(version(901L, 50L, 2));
        when(definitionMapper.selectById(50L)).thenReturn(definition(50L, 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 901L));
        assertEquals("报表版本记录不存在或无权访问", ex.getMessage());
    }

    @Test
    void detail_groupDefinition_visibleToCompany() {
        when(versionMapper.selectById(901L)).thenReturn(version(901L, 50L, 2));
        when(definitionMapper.selectById(50L)).thenReturn(definition(50L, null));
        assertEquals("首次发布", service.detail(1L, 901L).getChangeReason());
    }

    @Test
    void detail_missingCompany_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(null, 901L));
        assertEquals("缺少公司ID", ex.getMessage());
    }
}
