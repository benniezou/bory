package com.bory.gad.report.catalog;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportCategory;
import com.bory.gad.report.catalog.dto.ReportCategoryQuery;
import com.bory.gad.report.catalog.dto.ReportCategoryStatusRequest;
import com.bory.gad.report.catalog.dto.ReportCategoryUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportCategoryMapper;
import com.bory.gad.report.catalog.service.impl.ReportCategoryServiceImpl;
import com.bory.gad.report.catalog.service.impl.ReportCategoryTxService;
import com.bory.gad.report.catalog.vo.ReportCategoryVO;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表分类守卫：同公司范围唯一（集团 company_id IS NULL 应用层查重）、父分类同范围、层级/路径生成、
 * 防成环、存在子分类不可调整上级、编码不可修改、ACTIVE↔INACTIVE、公司隔离、CAS 与审计。
 */
class ReportCategoryGuardTest extends ReportGuardTestBase {

    private ReportCategoryMapper categoryMapper;
    private ReportCategoryTxService txService;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportCategoryServiceImpl service;

    @BeforeEach
    void setUp() {
        categoryMapper = mock(ReportCategoryMapper.class);
        txService = mock(ReportCategoryTxService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ReportCategoryServiceImpl(txService, categoryMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.create(any(ReportCategory.class), any(), any(), anyString(), anyString()))
                .thenReturn(2001L);
        when(categoryMapper.insert(any(ReportCategory.class))).thenAnswer(invocation -> {
            ReportCategory entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(categoryMapper.update(isNull(), any())).thenReturn(1);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
    }

    private static ReportCategoryUpsertRequest request() {
        ReportCategoryUpsertRequest request = new ReportCategoryUpsertRequest();
        request.setScopeType("COMPANY");
        request.setCompanyId(1L);
        request.setCategoryCode("RPT_SALES");
        request.setCategoryName("销售报表");
        request.setReason("初始化分类");
        return request;
    }

    private static ReportCategory category(long id, Long companyId, String code, String status) {
        ReportCategory category = new ReportCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode(code);
        category.setCategoryName("分类-" + code);
        category.setCategoryLevel(1);
        category.setCategoryPath("/" + code);
        category.setSortOrder(0);
        category.setStatus(status);
        category.setCreatedBy(1L);
        category.setCreatedAt(LocalDateTime.now());
        category.setUpdatedAt(LocalDateTime.now());
        return category;
    }

    // ------------------------------------------------------------ 新增

    @Test
    void create_companyScope_generatesRootLevelAndPath() {
        String id = service.create(request(), "k");
        assertEquals("2001", id);
        ArgumentCaptor<ReportCategory> captor = ArgumentCaptor.forClass(ReportCategory.class);
        verify(txService).create(captor.capture(), eq("初始化分类"), eq(operator), eq("k"),
                anyString());
        ReportCategory saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("RPT_SALES", saved.getCategoryCode());
        assertEquals("销售报表", saved.getCategoryName());
        assertEquals(1, saved.getCategoryLevel());
        assertEquals("/RPT_SALES", saved.getCategoryPath());
        assertEquals(0, saved.getSortOrder());
        assertEquals(ReportCatalogConstants.STATUS_ACTIVE, saved.getStatus());
        assertNull(saved.getParentId());
    }

    @Test
    void create_groupScope_companyIdNull() {
        ReportCategoryUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        service.create(request, "k");
        ArgumentCaptor<ReportCategory> captor = ArgumentCaptor.forClass(ReportCategory.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertNull(captor.getValue().getCompanyId());
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }

    @Test
    void create_scopeTypeInferredFromCompany_whenScopeTypeBlank() {
        ReportCategoryUpsertRequest request = request();
        request.setScopeType(null);
        service.create(request, "k");
        ArgumentCaptor<ReportCategory> captor = ArgumentCaptor.forClass(ReportCategory.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals(1L, captor.getValue().getCompanyId());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_scopeTypeInferredGroup_whenCompanyIdNull() {
        ReportCategoryUpsertRequest request = request();
        request.setScopeType(null);
        request.setCompanyId(null);
        service.create(request, "k");
        ArgumentCaptor<ReportCategory> captor = ArgumentCaptor.forClass(ReportCategory.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertNull(captor.getValue().getCompanyId());
    }

    @Test
    void create_invalidScopeType_throws() {
        ReportCategoryUpsertRequest request = request();
        request.setScopeType("TENANT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分类归属范围不正确：TENANT", ex.getMessage());
    }

    @Test
    void create_missingCompanyForCompanyScope_throws() {
        ReportCategoryUpsertRequest request = request();
        request.setCompanyId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("公司ID不能为空", ex.getMessage());
    }

    @Test
    void create_blankCode_throws() {
        ReportCategoryUpsertRequest request = request();
        request.setCategoryCode("  ");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分类编码不能为空", ex.getMessage());
    }

    @Test
    void create_negativeSortOrder_throws() {
        ReportCategoryUpsertRequest request = request();
        request.setSortOrder(-1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("排序不能为负数", ex.getMessage());
    }

    @Test
    void create_duplicateCode_companyScope_throws() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("分类编码已存在", ex.getMessage());
    }

    @Test
    void create_duplicateCode_groupScope_queriesIsNull() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);
        ReportCategoryUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分类编码已存在", ex.getMessage());
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<ReportCategory>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
        verify(categoryMapper).selectCount(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("IS NULL"), "集团公共分类查重必须使用 company_id IS NULL：" + sql);
    }

    @Test
    void create_withParent_generatesChildLevelAndPath() {
        ReportCategory parent = category(500L, 1L, "RPT_ROOT", ReportCatalogConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(500L)).thenReturn(parent);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(500L);
        service.create(request, "k");
        ArgumentCaptor<ReportCategory> captor = ArgumentCaptor.forClass(ReportCategory.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals(2, captor.getValue().getCategoryLevel());
        assertEquals("/RPT_ROOT/RPT_SALES", captor.getValue().getCategoryPath());
        assertEquals(500L, captor.getValue().getParentId());
    }

    @Test
    void create_parentNotFound_throws() {
        ReportCategoryUpsertRequest request = request();
        request.setParentId(500L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("父分类不存在", ex.getMessage());
    }

    @Test
    void create_parentDifferentCompany_throws() {
        ReportCategory parent = category(500L, 2L, "RPT_ROOT", ReportCatalogConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(500L)).thenReturn(parent);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(500L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("父分类必须与当前分类属于同一公司范围（同公司或均为集团公共分类）",
                ex.getMessage());
    }

    @Test
    void create_groupParentForCompanyChild_throws() {
        ReportCategory parent = category(500L, null, "RPT_ROOT", ReportCatalogConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(500L)).thenReturn(parent);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(500L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("父分类必须与当前分类属于同一公司范围（同公司或均为集团公共分类）",
                ex.getMessage());
    }

    @Test
    void create_parentAtMaxDepth_throws() {
        ReportCategory parent = category(500L, 1L, "RPT_DEEP", ReportCatalogConstants.STATUS_ACTIVE);
        parent.setCategoryLevel(ReportCatalogConstants.MAX_CATEGORY_DEPTH);
        when(categoryMapper.selectById(500L)).thenReturn(parent);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(500L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分类层级不能超过 20 级", ex.getMessage());
    }

    @Test
    void create_parentPathTooLong_throws() {
        ReportCategory parent = category(500L, 1L, "RPT_LONG", ReportCatalogConstants.STATUS_ACTIVE);
        parent.setCategoryPath("/" + "a".repeat(990));
        when(categoryMapper.selectById(500L)).thenReturn(parent);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(500L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分类路径超长，最多 1000 字符", ex.getMessage());
    }

    @Test
    void create_idempotencyReplay_returnsExistingIdWithoutInsert() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(8801L);
        assertEquals("8801", service.create(request(), "k"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_groupScopeToCompany_throwsScopeImmutable() {
        when(categoryMapper.selectById(10L)).thenReturn(
                category(10L, null, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE));
        ReportCategoryUpsertRequest request = request();
        request.setScopeType("COMPANY");
        request.setCompanyId(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("分类归属范围不允许修改", ex.getMessage());
    }

    @Test
    void update_companyMismatch_throwsNotFound() {
        when(categoryMapper.selectById(10L)).thenReturn(
                category(10L, 2L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_missingRecord_throwsNotFound() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_codeChanged_throwsImmutable() {
        when(categoryMapper.selectById(10L)).thenReturn(
                category(10L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE));
        ReportCategoryUpsertRequest request = request();
        request.setCategoryCode("RPT_OTHER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("分类编码不允许修改", ex.getMessage());
    }

    @Test
    void update_parentIsSelf_throws() {
        ReportCategory current = category(10L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(10L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("父分类不能是当前分类自身", ex.getMessage());
    }

    @Test
    void update_parentIsDescendant_throwsCycle() {
        ReportCategory current = category(10L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE);
        ReportCategory parent = category(20L, 1L, "RPT_CHILD", ReportCatalogConstants.STATUS_ACTIVE);
        parent.setParentId(10L);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(20L)).thenReturn(parent);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(20L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("父分类不能选择当前分类的下级分类", ex.getMessage());
    }

    @Test
    void update_parentChangeWithChildren_throws() {
        ReportCategory current = category(10L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE);
        ReportCategory parent = category(30L, 1L, "RPT_ROOT", ReportCatalogConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(30L)).thenReturn(parent);
        when(categoryMapper.selectCount(any())).thenReturn(0L, 1L);
        ReportCategoryUpsertRequest request = request();
        request.setParentId(30L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("存在子分类不允许调整上级分类", ex.getMessage());
    }

    @Test
    void update_success_passesPatchToTx() {
        ReportCategory current = category(10L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        ReportCategoryUpsertRequest request = request();
        request.setCategoryName("销售报表V2");
        request.setSortOrder(5);
        request.setRemark("备注");
        request.setReason("改名");
        service.update(10L, request, "k");
        ArgumentCaptor<ReportCategory> captor = ArgumentCaptor.forClass(ReportCategory.class);
        verify(txService).update(eq(current), captor.capture(), eq("改名"), eq(operator), eq("k"),
                anyString());
        ReportCategory patch = captor.getValue();
        assertEquals("销售报表V2", patch.getCategoryName());
        assertEquals(5, patch.getSortOrder());
        assertEquals("备注", patch.getRemark());
        assertEquals(1, patch.getCategoryLevel());
        assertEquals("/RPT_SALES", patch.getCategoryPath());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void update_idempotencyReplay_skipsLoadAndTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        service.update(10L, request(), "k");
        verify(categoryMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态

    @Test
    void changeStatus_activeToInactive_callsTransition() {
        ReportCategory current = category(10L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setStatus("INACTIVE");
        request.setReason("停用");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq("INACTIVE"), eq("停用"), eq(operator), eq("k"),
                anyString());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void changeStatus_sameStatus_throws() {
        when(categoryMapper.selectById(10L)).thenReturn(
                category(10L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE));
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表分类当前已处于 ACTIVE 状态，无需重复操作", ex.getMessage());
    }

    @Test
    void changeStatus_otherCompany_throwsNotFound() {
        when(categoryMapper.selectById(10L)).thenReturn(
                category(10L, 2L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE));
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }

    @Test
    void changeStatus_groupRow_skipsWritableCheck() {
        when(categoryMapper.selectById(10L)).thenReturn(
                category(10L, null, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE));
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(null, 10L, request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(txService).transition(any(), eq("INACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_invalidStatusValue_throws() {
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setTargetStatus("ARCHIVED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("目标状态不正确：ARCHIVED", ex.getMessage());
    }

    @Test
    void changeStatus_missingTarget_throws() {
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("目标状态不能为空", ex.getMessage());
    }

    @Test
    void changeStatus_anomalousCurrentStatus_throws() {
        when(categoryMapper.selectById(10L)).thenReturn(
                category(10L, 1L, "RPT_SALES", "UNKNOWN"));
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表分类当前状态异常", ex.getMessage());
    }

    @Test
    void changeStatus_companyMismatchPathAndBody_throws() {
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setCompanyId(2L);
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("公司ID不一致", ex.getMessage());
    }

    @Test
    void changeStatus_idempotencyReplay_skipsTransition() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        ReportCategoryStatusRequest request = new ReportCategoryStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService, never()).transition(any(), anyString(), any(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_nullQuery_throws() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", ex.getMessage());
    }

    @Test
    void page_missingCompany_throws() {
        ReportCategoryQuery query = new ReportCategoryQuery();
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("缺少公司ID", ex.getMessage());
    }

    @Test
    void page_mapsRecordsAndDerivesScopeType() {
        ReportCategory companyRow = category(10L, 1L, "RPT_SALES",
                ReportCatalogConstants.STATUS_ACTIVE);
        ReportCategory groupRow = category(11L, null, "RPT_GROUP",
                ReportCatalogConstants.STATUS_ACTIVE);
        Page<ReportCategory> page = new Page<>(1, 10, 2);
        page.setRecords(List.of(companyRow, groupRow));
        when(categoryMapper.selectPage(any(), any())).thenReturn(page);
        ReportCategoryQuery query = new ReportCategoryQuery();
        query.setCompanyId(1L);
        query.setKeyword("RPT");
        var result = service.page(query);
        assertEquals(2, result.getRecords().size());
        ReportCategoryVO first = result.getRecords().get(0);
        assertEquals("COMPANY", first.getScopeType());
        assertEquals("10", first.getId());
        assertEquals("1", first.getCompanyId());
        ReportCategoryVO second = result.getRecords().get(1);
        assertEquals("GROUP", second.getScopeType());
        assertNull(second.getCompanyId());
    }

    @Test
    void page_invalidScopeType_throws() {
        ReportCategoryQuery query = new ReportCategoryQuery();
        query.setCompanyId(1L);
        query.setScopeType("BAD");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("分类归属范围不正确：BAD", ex.getMessage());
    }

    @Test
    void detail_groupVisibleToCompany_detailOtherCompanyHidden() {
        when(categoryMapper.selectById(11L)).thenReturn(
                category(11L, null, "RPT_GROUP", ReportCatalogConstants.STATUS_ACTIVE));
        ReportCategoryVO vo = service.detail(1L, 11L);
        assertEquals("RPT_GROUP", vo.getCategoryCode());
        assertEquals("GROUP", vo.getScopeType());

        when(categoryMapper.selectById(12L)).thenReturn(
                category(12L, 2L, "RPT_OTHER", ReportCatalogConstants.STATUS_ACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 12L));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void detail_missingCompany_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(null, 11L));
        assertEquals("缺少公司ID", ex.getMessage());
    }

    // ------------------------------------------------------------ 写事务与审计

    @Test
    void tx_create_companyRow_writesAuditAndIdempotency() {
        ReportCategoryTxService realTx = new ReportCategoryTxService(categoryMapper, auditTrail,
                idempotencyGuard);
        ReportCategory entity = category(0L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE);
        Long id = realTx.create(entity, "初始化", operator, "k", "fp");
        assertEquals(2001L, id);
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_CATEGORY),
                eq(2001L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("ACTIVE"), eq("CREATE"),
                eq(operator), eq("初始化"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_CATEGORY, "k", "fp",
                2001L, 1L, 2L);
    }

    @Test
    void tx_create_groupRow_skipsAuditBecauseStatusLogCompanyNotNull() {
        ReportCategoryTxService realTx = new ReportCategoryTxService(categoryMapper, auditTrail,
                idempotencyGuard);
        ReportCategory entity = category(0L, null, "RPT_GROUP", ReportCatalogConstants.STATUS_ACTIVE);
        realTx.create(entity, "初始化", operator, "k", "fp");
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_CATEGORY, "k", "fp",
                2001L, null, 2L);
    }

    @Test
    void tx_create_duplicateKey_translatesMessage() {
        when(categoryMapper.insert(any(ReportCategory.class)))
                .thenThrow(new DuplicateKeyException("uk"));
        ReportCategoryTxService realTx = new ReportCategoryTxService(categoryMapper, auditTrail,
                idempotencyGuard);
        ReportCategory entity = category(0L, 1L, "RPT_SALES", ReportCatalogConstants.STATUS_ACTIVE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.create(entity, "r", operator, "k", "fp"));
        assertEquals("分类编码已存在", ex.getMessage());
    }

    @Test
    void tx_update_casZero_throwsConflict() {
        when(categoryMapper.update(isNull(), any())).thenReturn(0);
        ReportCategoryTxService realTx = new ReportCategoryTxService(categoryMapper, auditTrail,
                idempotencyGuard);
        ReportCategory current = category(10L, 1L, "RPT_SALES",
                ReportCatalogConstants.STATUS_ACTIVE);
        ReportCategory patch = category(10L, 1L, "RPT_SALES",
                ReportCatalogConstants.STATUS_ACTIVE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.update(current, patch, "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表分类已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
    }

    @Test
    void tx_transition_groupRow_skipsAuditAndChecksUpdated() {
        when(categoryMapper.update(isNull(), any())).thenReturn(0);
        ReportCategoryTxService realTx = new ReportCategoryTxService(categoryMapper, auditTrail,
                idempotencyGuard);
        ReportCategory current = category(10L, null, "RPT_GROUP",
                ReportCatalogConstants.STATUS_ACTIVE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.transition(current, "INACTIVE", "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表分类已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
    }
}
