package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryQuery;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenDishCategoryMapper;
import com.bory.gad.canteen.base.service.impl.CanteenDishCategoryServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenDishCategoryTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 菜品分类守卫：路径树拼接、防自引用/成环、有下级禁改父、编码不可改与启停矩阵。 */
class CanteenDishCategoryGuardTest extends CanteenBaseGuardTestBase {

    private CanteenDishCategoryTxService txService;

    private CanteenDishCategoryMapper categoryMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenDishCategoryServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenDishCategoryTxService.class);
        categoryMapper = mock(CanteenDishCategoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenDishCategoryServiceImpl(txService, categoryMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private CanteenDishCategoryUpsertRequest createRequest() {
        CanteenDishCategoryUpsertRequest request = new CanteenDishCategoryUpsertRequest();
        request.setCompanyId(1L);
        request.setCategoryCode(" HOT ");
        request.setCategoryName(" 热菜 ");
        return request;
    }

    private CanteenDishCategory category(long id, long companyId, Long parentId, String path, String status) {
        CanteenDishCategory category = new CanteenDishCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("HOT");
        category.setCategoryName("热菜");
        category.setParentId(parentId);
        category.setCategoryPath(path);
        category.setSortOrder(0);
        category.setStatus(status);
        return category;
    }

    private CanteenStatusRequest statusRequest(String targetStatus) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_buildsRootPathAndDefaults() {
        when(txService.create(any(CanteenDishCategory.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(51L);

        assertEquals("51", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenDishCategory> captor = ArgumentCaptor.forClass(CanteenDishCategory.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(captor.capture(), jsonCaptor.capture(), anyString(), eq(operator), eq("k"),
                anyString());
        CanteenDishCategory saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("HOT", saved.getCategoryCode());
        assertEquals("热菜", saved.getCategoryName());
        assertEquals("/HOT", saved.getCategoryPath());
        assertEquals(0, saved.getSortOrder());
        assertEquals(CanteenBaseConstants.STATUS_ACTIVE, saved.getStatus());
        assertTrue(jsonCaptor.getValue().contains("\"categoryPath\":\"/HOT\""));
    }

    @Test
    void create_buildsChildPathFromParent() {
        CanteenDishCategory parent = category(60L, 1L, null, "/HOT", CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(60L)).thenReturn(parent);
        CanteenDishCategoryUpsertRequest request = createRequest();
        request.setParentId(60L);
        request.setCategoryCode("MEAT");
        request.setCategoryName("荤菜");
        when(txService.create(any(CanteenDishCategory.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(52L);

        assertEquals("52", service.create(request, "k"));

        ArgumentCaptor<CanteenDishCategory> captor = ArgumentCaptor.forClass(CanteenDishCategory.class);
        verify(txService).create(captor.capture(), anyString(), anyString(), eq(operator), eq("k"),
                anyString());
        assertEquals("/HOT/MEAT", captor.getValue().getCategoryPath());
        assertEquals(60L, captor.getValue().getParentId());
    }

    @Test
    void create_rejectsMissingFieldsInvalidEnumsDuplicateCodeAndUnknownParent() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenDishCategoryUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        CanteenDishCategoryUpsertRequest negativeSort = createRequest();
        negativeSort.setSortOrder(-1);
        assertEquals("排序号不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeSort, "k")).getMessage());

        CanteenDishCategoryUpsertRequest blankCode = createRequest();
        blankCode.setCategoryCode(" ");
        assertEquals("分类编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        CanteenDishCategoryUpsertRequest blankName = createRequest();
        blankName.setCategoryName(" ");
        assertEquals("分类名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        CanteenDishCategoryUpsertRequest badStatus = createRequest();
        badStatus.setStatus("CLOSED");
        assertEquals("分类状态不正确：CLOSED", assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k")).getMessage());

        when(categoryMapper.selectCount(any())).thenReturn(1L);
        assertEquals("分类编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(categoryMapper.selectCount(any())).thenReturn(0L);
        CanteenDishCategoryUpsertRequest unknownParent = createRequest();
        unknownParent.setParentId(60L);
        assertEquals("菜品分类不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(unknownParent, "k")).getMessage());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_replaysIdempotentResultWithoutLookups() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(66L);

        assertEquals("66", service.create(createRequest(), "k"));

        verify(categoryMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsCodeChangeStatusChangeAndSelfParent() {
        CanteenDishCategory current = category(10L, 1L, null, "/HOT",
                CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);

        CanteenDishCategoryUpsertRequest codeChange = createRequest();
        codeChange.setId(10L);
        codeChange.setCategoryCode("COLD");
        assertEquals("分类编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(codeChange, "k")).getMessage());

        CanteenDishCategoryUpsertRequest statusChange = createRequest();
        statusChange.setId(10L);
        statusChange.setStatus("INACTIVE");
        assertEquals("分类状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());

        when(categoryMapper.selectCount(any())).thenReturn(0L);
        CanteenDishCategoryUpsertRequest selfParent = createRequest();
        selfParent.setId(10L);
        selfParent.setParentId(10L);
        assertEquals("上级分类不能选择自身或其下级", assertThrows(ServiceException.class,
                () -> service.update(selfParent, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_rejectsChildrenAncestorCycleAndUnknownParent() {
        CanteenDishCategory current = category(10L, 1L, null, "/HOT",
                CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        CanteenDishCategoryUpsertRequest moveUnder20 = createRequest();
        moveUnder20.setId(10L);
        moveUnder20.setParentId(20L);

        when(categoryMapper.selectCount(any())).thenReturn(1L);
        assertEquals("存在下级分类时不允许调整上级分类", assertThrows(ServiceException.class,
                () -> service.update(moveUnder20, "k")).getMessage());

        when(categoryMapper.selectCount(any())).thenReturn(0L);
        CanteenDishCategory node20 = category(20L, 1L, 10L, "/X", CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(20L)).thenReturn(node20);
        assertEquals("上级分类不能选择自身或其下级", assertThrows(ServiceException.class,
                () -> service.update(moveUnder20, "k")).getMessage());

        CanteenDishCategoryUpsertRequest moveUnder30 = createRequest();
        moveUnder30.setId(10L);
        moveUnder30.setParentId(30L);
        assertEquals("上级分类不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(moveUnder30, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_rebuildsPathWhenParentChanges() {
        CanteenDishCategory current = category(10L, 1L, null, "/HOT",
                CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        CanteenDishCategory parent = category(20L, 1L, null, "/ROOT",
                CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(20L)).thenReturn(parent);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        CanteenDishCategoryUpsertRequest request = createRequest();
        request.setId(10L);
        request.setParentId(20L);
        request.setCategoryName("热菜（迁移）");

        service.update(request, "k");

        ArgumentCaptor<CanteenDishCategory> patchCaptor = ArgumentCaptor.forClass(CanteenDishCategory.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("/ROOT/HOT", patchCaptor.getValue().getCategoryPath());
        assertEquals(20L, patchCaptor.getValue().getParentId());
        assertTrue(beforeCaptor.getValue().contains("\"categoryPath\":\"/HOT\""));
        assertTrue(afterCaptor.getValue().contains("\"categoryPath\":\"/ROOT/HOT\""));
    }

    @Test
    void changeStatus_appliesActiveInactiveMatrixAndRejectsInvalid() {
        CanteenDishCategory current = category(10L, 1L, null, "/HOT",
                CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(10L)).thenReturn(current);

        service.changeStatus(1L, 10L, statusRequest("INACTIVE"), "k");
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.STATUS_INACTIVE), anyString(),
                anyString(), eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());

        assertEquals("分类状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("ACTIVE"), "k")).getMessage());
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("BAD"), "k")).getMessage());
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest(null), "k")).getMessage());

        current.setStatus("CLOSED");
        assertEquals("分类状态不允许从 CLOSED 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("ACTIVE"), "k")).getMessage());
    }

    @Test
    void pageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenDishCategoryQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 10L)).getMessage());
        assertEquals("分类ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("菜品分类不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 10L)).getMessage());
    }
}
