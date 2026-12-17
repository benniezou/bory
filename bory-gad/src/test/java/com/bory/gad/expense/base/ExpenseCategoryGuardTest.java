package com.bory.gad.expense.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.dto.ExpenseCategoryQuery;
import com.bory.gad.expense.base.dto.ExpenseCategoryStatusRequest;
import com.bory.gad.expense.base.dto.ExpenseCategoryUpsertRequest;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.base.mapper.ExpensePolicyMapper;
import com.bory.gad.expense.base.service.impl.ExpenseCategoryServiceImpl;
import com.bory.gad.expense.base.service.impl.ExpenseCategoryTxService;
import com.bory.gad.expense.base.vo.ExpenseCategoryVO;
import com.bory.gad.expense.bill.mapper.ExpenseBillLineMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政费用分类守卫：编码公司内唯一、上级同公司且禁成环、category_path 服务端生成、
 * 费用性质/税率/标志位/排序校验、停用被引用禁改、状态 ACTIVE↔INACTIVE、无物理删除、幂等与 CAS。
 */
class ExpenseCategoryGuardTest extends ExpenseGuardTestBase {

    private ExpenseCategoryMapper categoryMapper;
    private ExpensePolicyMapper policyMapper;
    private ExpenseBillMapper billMapper;
    private ExpenseBillLineMapper billLineMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpenseCategoryServiceImpl service;

    @BeforeEach
    void setUp() {
        categoryMapper = mock(ExpenseCategoryMapper.class);
        policyMapper = mock(ExpensePolicyMapper.class);
        billMapper = mock(ExpenseBillMapper.class);
        billLineMapper = mock(ExpenseBillLineMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ExpenseCategoryTxService realTx = new ExpenseCategoryTxService(categoryMapper, auditTrail,
                idempotencyGuard);
        service = new ExpenseCategoryServiceImpl(realTx, categoryMapper, policyMapper, billMapper,
                billLineMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(categoryMapper.insert(any(ExpenseCategory.class))).thenAnswer(invocation -> {
            ExpenseCategory entity = invocation.getArgument(0);
            entity.setId(1001L);
            return 1;
        });
        when(categoryMapper.update(isNull(), any())).thenReturn(1);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(policyMapper.selectCount(any())).thenReturn(0L);
        when(billMapper.selectCount(any())).thenReturn(0L);
        when(billLineMapper.selectCount(any())).thenReturn(0L);
    }

    private static ExpenseCategoryUpsertRequest request() {
        ExpenseCategoryUpsertRequest request = new ExpenseCategoryUpsertRequest();
        request.setCompanyId(1L);
        request.setCategoryCode(" TRAVEL ");
        request.setCategoryName(" 差旅费 ");
        request.setExpenseNature("operating");
        request.setDefaultTaxRate(new BigDecimal("0.06"));
        request.setRequiresInvoice(1);
        request.setRequiresBudget(1);
        request.setSortOrder(1);
        request.setRemark(" 备注 ");
        return request;
    }

    private static ExpenseCategory category(long id, long companyId, String status) {
        ExpenseCategory category = new ExpenseCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("TRAVEL");
        category.setCategoryName("差旅费");
        category.setCategoryPath("/TRAVEL");
        category.setExpenseNature("OPERATING");
        category.setDefaultTaxRate(new BigDecimal("0.06"));
        category.setRequiresInvoice(1);
        category.setRequiresBudget(1);
        category.setStatus(status);
        category.setSortOrder(1);
        category.setRemark("备注");
        category.setCreatedBy(7L);
        return category;
    }

    private static ExpenseCategoryStatusRequest statusRequest(String status) {
        ExpenseCategoryStatusRequest request = new ExpenseCategoryStatusRequest();
        request.setStatus(status);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesFieldsGeneratesPathAndRecordsAudit() {
        String id = service.create(request(), "k");
        assertEquals("1001", id);
        ArgumentCaptor<ExpenseCategory> captor = ArgumentCaptor.forClass(ExpenseCategory.class);
        verify(categoryMapper).insert(captor.capture());
        ExpenseCategory saved = captor.getValue();
        assertEquals("TRAVEL", saved.getCategoryCode());
        assertEquals("差旅费", saved.getCategoryName());
        assertEquals("OPERATING", saved.getExpenseNature());
        assertEquals("/TRAVEL", saved.getCategoryPath());
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals(0, new BigDecimal("0.06").compareTo(saved.getDefaultTaxRate()));
        assertEquals(1, saved.getRequiresInvoice());
        assertEquals(1, saved.getRequiresBudget());
        assertEquals("备注", saved.getRemark());
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_CATEGORY), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("ACTIVE"), eq("CREATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(ExpenseBaseConstants.BIZ_CATEGORY), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    @Test
    void create_parentGeneratesNestedPath() {
        ExpenseCategory parent = category(10L, 1L, "ACTIVE");
        parent.setCategoryCode("ADMIN");
        parent.setCategoryPath("/ADMIN");
        parent.setParentId(null);
        when(categoryMapper.selectById(10L)).thenReturn(parent);
        ExpenseCategoryUpsertRequest request = request();
        request.setParentId(10L);
        service.create(request, "k");
        ArgumentCaptor<ExpenseCategory> captor = ArgumentCaptor.forClass(ExpenseCategory.class);
        verify(categoryMapper).insert(captor.capture());
        assertEquals("/ADMIN/TRAVEL", captor.getValue().getCategoryPath());
        assertEquals(10L, captor.getValue().getParentId());
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("费用分类编码已存在"));
        verify(categoryMapper, never()).insert(any(ExpenseCategory.class));
    }

    @Test
    void create_rejectsParentFromOtherCompany() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 2L, "ACTIVE"));
        ExpenseCategoryUpsertRequest request = request();
        request.setParentId(10L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("上级分类不存在或无权访问"));
    }

    @Test
    void create_rejectsDeepOrCyclicParentChain() {
        ExpenseCategory loop = category(10L, 1L, "ACTIVE");
        loop.setParentId(10L);
        when(categoryMapper.selectById(10L)).thenReturn(loop);
        ExpenseCategoryUpsertRequest request = request();
        request.setParentId(10L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("费用分类层级过深"));
    }

    @Test
    void create_rejectsInvalidNature() {
        ExpenseCategoryUpsertRequest request = request();
        request.setExpenseNature("BAD");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("费用性质不正确"));
    }

    @Test
    void create_rejectsTaxRateOverOne() {
        ExpenseCategoryUpsertRequest request = request();
        request.setDefaultTaxRate(new BigDecimal("1.5"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("默认税率必须在 0 到 1 之间"));
    }

    @Test
    void create_rejectsNegativeTaxRate() {
        ExpenseCategoryUpsertRequest request = request();
        request.setDefaultTaxRate(new BigDecimal("-0.01"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("默认税率必须在 0 到 1 之间"));
    }

    @Test
    void create_rejectsTaxRateWithTooManyScaleDigits() {
        ExpenseCategoryUpsertRequest request = request();
        request.setDefaultTaxRate(new BigDecimal("0.12345"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("小数位超长"));
    }

    @Test
    void create_rejectsInvalidFlag() {
        ExpenseCategoryUpsertRequest request = request();
        request.setRequiresInvoice(2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("只能为 0 或 1"));
    }

    @Test
    void create_rejectsNegativeSortOrder() {
        ExpenseCategoryUpsertRequest request = request();
        request.setSortOrder(-1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("排序号不能为负数"));
    }

    @Test
    void create_rejectsBlankCodeOrName() {
        ExpenseCategoryUpsertRequest request = request();
        request.setCategoryCode("  ");
        assertThrows(ServiceException.class, () -> service.create(request, "k"));
        ExpenseCategoryUpsertRequest request2 = request();
        request2.setCategoryCode("TRAVEL");
        request2.setCategoryName(" ");
        assertThrows(ServiceException.class, () -> service.create(request2, "k"));
    }

    @Test
    void create_rejectsInvalidCompanyScope() {
        doThrow(new ServiceException("无权操作该公司")).when(companyScopeResolver)
                .assertWritable(2L, 1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("无权操作该公司"));
        verify(categoryMapper, never()).insert(any(ExpenseCategory.class));
    }

    @Test
    void create_translatesDuplicateKeyRace() {
        when(categoryMapper.insert(any(ExpenseCategory.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("费用分类编码已存在"));
        verify(auditTrail, never()).logStatus(anyLong(), anyString(), anyLong(), anyString(),
                anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void create_replaysIdempotentResultWithoutInsert() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(1001L);
        assertEquals("1001", service.create(request(), "k"));
        verify(categoryMapper, never()).insert(any(ExpenseCategory.class));
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsCodeChange() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        ExpenseCategoryUpsertRequest request = request();
        request.setCategoryCode("OTHER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k"));
        assertTrue(ex.getMessage().contains("费用分类编码不允许修改"));
    }

    @Test
    void update_rejectsStatusChangeViaEdit() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        ExpenseCategoryUpsertRequest request = request();
        request.setStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k"));
        assertTrue(ex.getMessage().contains("费用分类状态请通过状态变更接口维护"));
    }

    @Test
    void update_rejectsInactiveReferencedCategory() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "INACTIVE"));
        when(policyMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(1001L, request(), "k"));
        assertTrue(ex.getMessage().contains("停用费用分类已被引用，不允许修改"));
        verify(categoryMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsSelfAsParent() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        ExpenseCategoryUpsertRequest request = request();
        request.setParentId(1001L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k"));
        assertTrue(ex.getMessage().contains("上级分类不能选择自身或其下级"));
    }

    @Test
    void update_rejectsParentChangeWhenChildrenExist() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        when(categoryMapper.selectCount(any())).thenReturn(0L, 1L);
        ExpenseCategoryUpsertRequest request = request();
        request.setParentId(20L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k"));
        assertTrue(ex.getMessage().contains("存在下级分类时不允许调整上级分类"));
    }

    @Test
    void update_recomputesPathWhenParentChanged() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        ExpenseCategory parent = category(20L, 1L, "ACTIVE");
        parent.setCategoryCode("ADMIN");
        parent.setCategoryPath("/ADMIN");
        parent.setParentId(null);
        when(categoryMapper.selectById(20L)).thenReturn(parent);
        ExpenseCategoryUpsertRequest request = request();
        request.setParentId(20L);
        request.setCategoryName("差旅费-新");
        service.update(1001L, request, "k");
        verify(categoryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_CATEGORY), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"), eq("UPDATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(ExpenseBaseConstants.BIZ_CATEGORY), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    @Test
    void update_activeCategory_okAndRecordsUpdate() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        ExpenseCategoryUpsertRequest request = request();
        request.setExpenseNature("capital");
        request.setRequiresInvoice(0);
        service.update(1001L, request, "k");
        verify(categoryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_CATEGORY), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"), eq("UPDATE"), eq(operator),
                anyString());
    }

    @Test
    void update_casConflictThrows() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        when(categoryMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(1001L, request(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void changeStatus_activeToInactive_ok() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        service.changeStatus(1L, 1001L, statusRequest("inactive"), "k");
        verify(categoryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_CATEGORY), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("INACTIVE"), eq("STATUS_CHANGE"),
                eq(operator), anyString());
    }

    @Test
    void changeStatus_inactiveToActive_ok() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "INACTIVE"));
        service.changeStatus(1L, 1001L, statusRequest("ACTIVE"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_CATEGORY), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("INACTIVE"), eq("ACTIVE"), eq("STATUS_CHANGE"),
                eq(operator), anyString());
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest("ACTIVE"), "k"));
        assertTrue(ex.getMessage().contains("无需重复操作"));
        verify(categoryMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_rejectsUnknownTargetStatus() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest("DELETED"), "k"));
        assertTrue(ex.getMessage().contains("费用分类状态不正确"));
    }

    @Test
    void changeStatus_rejectsCompanyMismatchBetweenPathAndBody() {
        ExpenseCategoryStatusRequest request = statusRequest("INACTIVE");
        request.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, request, "k"));
        assertTrue(ex.getMessage().contains("请求体公司ID与路径公司ID不一致"));
    }

    @Test
    void changeStatus_casConflictThrows() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 1L, "ACTIVE"));
        when(categoryMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest("INACTIVE"), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(1001L);
        service.changeStatus(1L, 1001L, statusRequest("INACTIVE"), "k");
        verify(categoryMapper, never()).update(isNull(), any());
        verify(auditTrail, never()).logStatus(anyLong(), anyString(), anyLong(), anyString(),
                anyString(), anyString(), anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_rejectsCrossCompanyAccess() {
        when(categoryMapper.selectById(1001L)).thenReturn(category(1001L, 2L, "ACTIVE"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 1001L));
        assertTrue(ex.getMessage().contains("费用分类不存在或无权访问"));
    }

    @Test
    void page_mapsRecordsToVO() {
        ExpenseCategory entity = category(1001L, 1L, "ACTIVE");
        Page<ExpenseCategory> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(entity));
        when(categoryMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseCategoryQuery query = new ExpenseCategoryQuery();
        query.setCompanyId(1L);
        query.setStatus("active");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        ExpenseCategoryVO vo = result.getRecords().get(0);
        assertEquals("1001", vo.getId());
        assertEquals("TRAVEL", vo.getCategoryCode());
        assertEquals("ACTIVE", vo.getStatus());
    }

    @Test
    void page_rejectsInvalidStatusFilter() {
        ExpenseCategoryQuery query = new ExpenseCategoryQuery();
        query.setCompanyId(1L);
        query.setStatus("BAD");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertTrue(ex.getMessage().contains("分类状态不正确：BAD"));
    }
}
