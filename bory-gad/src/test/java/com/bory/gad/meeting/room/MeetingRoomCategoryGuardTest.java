package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoomCategory;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryUpsertRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCategoryServiceImpl;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCategoryTxService;
import com.bory.gad.meeting.room.vo.MeetingRoomCategoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室分类编排守卫：集团级（company_id 空）与公司级归属、编码唯一（含空值安全）、
 * 父分类同公司/集团级、禁止选自己/成环、层级上限 5、有子分类禁止改上级、归属范围不可改、
 * 启停同状态拦截，以及分类树装配与公司隔离。
 */
class MeetingRoomCategoryGuardTest extends MeetingRoomGuardTestBase {

    private static final String BIZ = MeetingRoomConstants.BIZ_CATEGORY;

    private MeetingRoomCategoryTxService txService;

    private MeetingRoomCategoryMapper categoryMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomCategoryServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomCategoryTxService.class);
        categoryMapper = mock(MeetingRoomCategoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomCategoryServiceImpl(txService, categoryMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private MeetingRoomCategoryUpsertRequest createRequest(Long companyId, String scopeType) {
        MeetingRoomCategoryUpsertRequest request = new MeetingRoomCategoryUpsertRequest();
        request.setCompanyId(companyId);
        request.setScopeType(scopeType);
        request.setCategoryCode("MEETING_STD");
        request.setCategoryName("标准会议室");
        return request;
    }

    private MeetingRoomCategory category(long id, Long companyId, Long parentId, Integer level, String status) {
        MeetingRoomCategory category = new MeetingRoomCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setParentId(parentId);
        category.setCategoryLevel(level);
        category.setStatus(status);
        category.setSortOrder(1);
        category.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        return category;
    }

    private MeetingRoomConfigStatusRequest statusRequest(String target, String reason) {
        MeetingRoomConfigStatusRequest request = new MeetingRoomConfigStatusRequest();
        request.setTargetStatus(target);
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_groupCategorySkipsWritableCheck() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomCategory.class), eq(operator), eq("k"), anyString())).thenReturn(100L);

        String result = service.create(createRequest(null, "GROUP"), "k");

        assertEquals("100", result);
        verify(companyScopeResolver, never()).assertWritable(any(), any());
        ArgumentCaptor<MeetingRoomCategory> captor = ArgumentCaptor.forClass(MeetingRoomCategory.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        MeetingRoomCategory saved = captor.getValue();
        assertNull(saved.getCompanyId());
        assertNull(saved.getParentId());
        assertEquals(1, saved.getCategoryLevel());
        assertEquals(MeetingRoomConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals(0, saved.getSortOrder());
        assertEquals("MEETING_STD", saved.getCategoryCode());
    }

    @Test
    void create_infersGroupScopeWhenCompanyIdAndScopeAreBlank() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomCategory.class), eq(operator), eq("k"), anyString())).thenReturn(101L);

        String result = service.create(createRequest(null, null), "k");

        assertEquals("101", result);
        verify(companyScopeResolver, never()).assertWritable(any(), any());
        ArgumentCaptor<MeetingRoomCategory> captor = ArgumentCaptor.forClass(MeetingRoomCategory.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertNull(captor.getValue().getCompanyId());
    }

    @Test
    void create_companyCategoryAssertsWritable() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomCategory.class), eq(operator), eq("k"), anyString())).thenReturn(102L);

        String result = service.create(createRequest(1L, null), "k");

        assertEquals("102", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomCategory> captor = ArgumentCaptor.forClass(MeetingRoomCategory.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(1L, captor.getValue().getCompanyId());
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, "COMPANY"), "k"));

        assertTrue(ex.getMessage().contains("分类编码已存在"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsMissingForeignAndTooDeepParent() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        MeetingRoomCategoryUpsertRequest missingParentReq = createRequest(1L, "COMPANY");
        missingParentReq.setParentId(50L);
        when(categoryMapper.selectById(50L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.create(missingParentReq, "k"));
        assertTrue(missing.getMessage().contains("父分类不存在"));

        MeetingRoomCategoryUpsertRequest foreignParentReq = createRequest(1L, "COMPANY");
        foreignParentReq.setParentId(51L);
        when(categoryMapper.selectById(51L)).thenReturn(category(51L, 2L, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        ServiceException foreign = assertThrows(ServiceException.class,
                () -> service.create(foreignParentReq, "k"));
        assertTrue(foreign.getMessage().contains("父分类必须与当前分类属于同一公司或为集团级分类"));

        MeetingRoomCategoryUpsertRequest deepParentReq = createRequest(1L, "COMPANY");
        deepParentReq.setParentId(52L);
        when(categoryMapper.selectById(52L)).thenReturn(category(52L, 1L, 40L, 5,
                MeetingRoomConstants.STATUS_ACTIVE));
        ServiceException deep = assertThrows(ServiceException.class,
                () -> service.create(deepParentReq, "k"));
        assertTrue(deep.getMessage().contains("分类层级不能超过 5 级"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_allowsGroupParentAndComputesLevel() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.selectById(60L)).thenReturn(category(60L, null, null, 2,
                MeetingRoomConstants.STATUS_ACTIVE));
        when(txService.create(any(MeetingRoomCategory.class), eq(operator), eq("k"), anyString())).thenReturn(103L);
        MeetingRoomCategoryUpsertRequest request = createRequest(1L, "COMPANY");
        request.setParentId(60L);
        request.setDescription("说明");
        request.setSortOrder(3);

        String result = service.create(request, "k");

        assertEquals("103", result);
        ArgumentCaptor<MeetingRoomCategory> captor = ArgumentCaptor.forClass(MeetingRoomCategory.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(60L, captor.getValue().getParentId());
        assertEquals(3, captor.getValue().getCategoryLevel());
        assertEquals("说明", captor.getValue().getDescription());
        assertEquals(3, captor.getValue().getSortOrder());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(77L);

        String result = service.create(createRequest(1L, "COMPANY"), "k");

        assertEquals("77", result);
        verify(categoryMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_groupCategoryRejectsScopeChange() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, null, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        MeetingRoomCategoryUpsertRequest request = createRequest(1L, "COMPANY");
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("分类归属范围不允许修改"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_companyCategoryRejectsForeignAndAssertsWritable() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 2L, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        MeetingRoomCategoryUpsertRequest foreignReq = createRequest(1L, "COMPANY");
        foreignReq.setId(10L);
        ServiceException foreign = assertThrows(ServiceException.class, () -> service.update(foreignReq, "k"));
        assertTrue(foreign.getMessage().contains("会议室分类不存在或无权访问"));
        verify(companyScopeResolver, never()).assertWritable(any(), any());

        MeetingRoomCategory current = category(11L, 1L, null, 1, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(11L)).thenReturn(current);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        MeetingRoomCategoryUpsertRequest request = createRequest(1L, "COMPANY");
        request.setId(11L);
        request.setCategoryCode("NEW_CODE");
        request.setCategoryName("新分类");
        request.setSortOrder(9);

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomCategory> patchCaptor = ArgumentCaptor.forClass(MeetingRoomCategory.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        MeetingRoomCategory patch = patchCaptor.getValue();
        assertEquals("NEW_CODE", patch.getCategoryCode());
        assertEquals("新分类", patch.getCategoryName());
        assertEquals(1, patch.getCategoryLevel());
        assertEquals(9, patch.getSortOrder());
    }

    @Test
    void update_blocksParentChangeWhenChildrenExist() {
        MeetingRoomCategory current = category(10L, 1L, null, 1, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(20L)).thenReturn(category(20L, 1L, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        // 第一次 selectCount 为编码唯一校验（0），第二次为存在子分类校验（1）
        when(categoryMapper.selectCount(any())).thenReturn(0L, 1L);
        MeetingRoomCategoryUpsertRequest request = createRequest(1L, "COMPANY");
        request.setId(10L);
        request.setParentId(20L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("存在子分类不允许调整上级分类"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsSelfParentAndCycle() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        MeetingRoomCategoryUpsertRequest selfReq = createRequest(1L, "COMPANY");
        selfReq.setId(10L);
        selfReq.setParentId(10L);
        ServiceException selfEx = assertThrows(ServiceException.class, () -> service.update(selfReq, "k"));
        assertTrue(selfEx.getMessage().contains("父分类不能是当前分类自身"));

        when(categoryMapper.selectById(20L)).thenReturn(category(20L, 1L, 10L, 2,
                MeetingRoomConstants.STATUS_ACTIVE));
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        MeetingRoomCategoryUpsertRequest cycleReq = createRequest(1L, "COMPANY");
        cycleReq.setId(10L);
        cycleReq.setParentId(20L);
        ServiceException cycleEx = assertThrows(ServiceException.class, () -> service.update(cycleReq, "k"));
        assertTrue(cycleEx.getMessage().contains("父分类不能选择当前分类的下级分类"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_keepsSameParentWithoutChildCheckAndReplaysIdempotent() {
        MeetingRoomCategory current = category(10L, 1L, null, 1, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        MeetingRoomCategoryUpsertRequest request = createRequest(1L, "COMPANY");
        request.setId(10L);

        service.update(request, "k");

        verify(categoryMapper, org.mockito.Mockito.times(1)).selectCount(any());
        verify(txService).update(eq(current), any(MeetingRoomCategory.class), eq(operator), eq("k"), anyString());

        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(5L);
        service.update(request, "k");
        verify(categoryMapper, org.mockito.Mockito.times(1)).selectById(10L);
    }

    // ------------------------------------------------------------ 启停

    @Test
    void changeStatus_groupCategorySkipsWritableCheck() {
        MeetingRoomCategory current = category(20L, null, null, 1, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(20L)).thenReturn(current);

        service.changeStatus(null, 20L, statusRequest("disabled", "集团停用"), "k");

        verify(companyScopeResolver, never()).assertWritable(any(), any());
        verify(txService).transition(eq(current), eq(MeetingRoomConstants.STATUS_DISABLED), eq("集团停用"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_companyCategoryRejectsForeignAndSameStatus() {
        MeetingRoomCategory current = category(21L, 1L, null, 1, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(21L)).thenReturn(current);

        ServiceException foreign = assertThrows(ServiceException.class,
                () -> service.changeStatus(2L, 21L, statusRequest("DISABLED", "停用"), "k"));
        assertTrue(foreign.getMessage().contains("会议室分类不存在或无权访问"));

        ServiceException same = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 21L, statusRequest("ACTIVE", "无变化"), "k"));
        assertTrue(same.getMessage().contains("会议室分类状态不能从 ACTIVE 变更为 ACTIVE"));

        ServiceException invalid = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 21L, statusRequest("FROZEN", "停用"), "k"));
        assertTrue(invalid.getMessage().contains("目标状态不正确：FROZEN"));
        verify(txService, never()).transition(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_groupCategoryRejectsNonPositiveCompanyId() {
        when(categoryMapper.selectById(22L)).thenReturn(category(22L, null, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(0L, 22L, statusRequest("DISABLED", "停用"), "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(txService, never()).transition(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void tree_buildsHierarchyFromGroupAndCompanyRows() {
        MeetingRoomCategory groupRoot = category(1L, null, null, 1, MeetingRoomConstants.STATUS_ACTIVE);
        MeetingRoomCategory companyRoot = category(2L, 1L, null, 1, MeetingRoomConstants.STATUS_ACTIVE);
        MeetingRoomCategory child = category(3L, 1L, 1L, 2, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.selectList(any())).thenReturn(List.of(groupRoot, companyRoot, child));

        List<MeetingRoomCategoryVO> roots = service.tree(1L, "ACTIVE");

        assertEquals(2, roots.size());
        MeetingRoomCategoryVO groupVo = roots.get(0);
        assertEquals("1", groupVo.getId());
        assertNull(groupVo.getCompanyId());
        assertEquals(MeetingRoomConstants.SCOPE_GROUP, groupVo.getScopeType());
        assertEquals("2026-01-02 03:04:05", groupVo.getCreatedAt());
        assertEquals(1, groupVo.getChildren().size());
        MeetingRoomCategoryVO childVo = groupVo.getChildren().get(0);
        assertEquals("3", childVo.getId());
        assertEquals("1", childVo.getParentId());
        assertEquals(MeetingRoomConstants.SCOPE_COMPANY, childVo.getScopeType());
        assertEquals("1", childVo.getCompanyId());
        MeetingRoomCategoryVO companyVo = roots.get(1);
        assertEquals("2", companyVo.getId());
        assertEquals(MeetingRoomConstants.SCOPE_COMPANY, companyVo.getScopeType());
        assertTrue(companyVo.getChildren().isEmpty());
    }

    @Test
    void tree_returnsEmptyWhenNoRowsAndValidatesStatus() {
        when(categoryMapper.selectList(any())).thenReturn(null);
        assertTrue(service.tree(1L, null).isEmpty());

        ServiceException badStatus = assertThrows(ServiceException.class, () -> service.tree(1L, "ON"));
        assertTrue(badStatus.getMessage().contains("分类状态不正确：ON"));
        ServiceException noCompany = assertThrows(ServiceException.class, () -> service.tree(null, null));
        assertTrue(noCompany.getMessage().contains("缺少公司ID"));
    }

    @Test
    void detail_allowsGroupAndOwnCompanyRejectsForeign() {
        when(categoryMapper.selectById(30L)).thenReturn(category(30L, null, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        MeetingRoomCategoryVO groupVo = service.detail(1L, 30L);
        assertEquals(MeetingRoomConstants.SCOPE_GROUP, groupVo.getScopeType());
        assertNull(groupVo.getCompanyId());

        when(categoryMapper.selectById(31L)).thenReturn(category(31L, 2L, null, 1,
                MeetingRoomConstants.STATUS_ACTIVE));
        ServiceException foreign = assertThrows(ServiceException.class, () -> service.detail(1L, 31L));
        assertTrue(foreign.getMessage().contains("会议室分类不存在或无权访问"));

        when(categoryMapper.selectById(32L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.detail(1L, 32L));
        assertTrue(missing.getMessage().contains("会议室分类不存在或无权访问"));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_mapsGroupScopeAndCapsPageSize() {
        Page<MeetingRoomCategory> source = new Page<>(2, 200);
        source.setRecords(List.of(category(50L, null, null, 1, MeetingRoomConstants.STATUS_ACTIVE)));
        source.setTotal(1L);
        when(categoryMapper.selectPage(any(Page.class), any())).thenReturn(source);
        MeetingRoomCategoryQuery query = new MeetingRoomCategoryQuery();
        query.setCompanyId(1L);
        query.setScopeType("group");
        query.setStatus("active");
        query.setKeyword("会议");
        query.setPageNum(2L);
        query.setPageSize(500L);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        MeetingRoomCategoryVO vo = result.getRecords().get(0);
        assertEquals("50", vo.getId());
        assertEquals(MeetingRoomConstants.SCOPE_GROUP, vo.getScopeType());
        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        verify(categoryMapper).selectPage(pageCaptor.capture(), any());
        assertEquals(2L, pageCaptor.getValue().getCurrent());
        assertEquals(200L, pageCaptor.getValue().getSize());
    }

    @Test
    void page_validatesCompanyScopeAndStatus() {
        MeetingRoomCategoryQuery noCompany = new MeetingRoomCategoryQuery();
        ServiceException companyEx = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertTrue(companyEx.getMessage().contains("缺少公司ID"));

        MeetingRoomCategoryQuery badScope = new MeetingRoomCategoryQuery();
        badScope.setCompanyId(1L);
        badScope.setScopeType("TENANT");
        ServiceException scopeEx = assertThrows(ServiceException.class, () -> service.page(badScope));
        assertTrue(scopeEx.getMessage().contains("分类归属范围不正确：TENANT"));

        MeetingRoomCategoryQuery badStatus = new MeetingRoomCategoryQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("ON");
        ServiceException statusEx = assertThrows(ServiceException.class, () -> service.page(badStatus));
        assertTrue(statusEx.getMessage().contains("分类状态不正确：ON"));
        verify(categoryMapper, never()).selectPage(any(), any());
    }
}
