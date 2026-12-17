package com.bory.gad.expense.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.domain.ExpensePolicy;
import com.bory.gad.expense.base.dto.ExpensePolicyQuery;
import com.bory.gad.expense.base.dto.ExpensePolicyStatusRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyUpsertRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyVersionRequest;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.base.mapper.ExpensePolicyMapper;
import com.bory.gad.expense.base.service.impl.ExpensePolicyServiceImpl;
import com.bory.gad.expense.base.service.impl.ExpensePolicyTxService;
import com.bory.gad.expense.base.vo.ExpensePolicyVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 行政费用政策守卫：(company_id, policy_code, policy_version) 唯一、版本正整数、仅 DRAFT 可编辑、
 * DRAFT→ACTIVE↔INACTIVE、生效后可升版本（新版本 DRAFT）、分类同公司、币种 3 位、金额上限 &gt;0、日期范围与标志位。
 */
class ExpensePolicyGuardTest extends ExpenseGuardTestBase {

    private ExpensePolicyMapper policyMapper;
    private ExpenseCategoryMapper categoryMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpensePolicyServiceImpl service;

    @BeforeEach
    void setUp() {
        policyMapper = mock(ExpensePolicyMapper.class);
        categoryMapper = mock(ExpenseCategoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ExpensePolicyTxService realTx = new ExpensePolicyTxService(policyMapper, auditTrail,
                idempotencyGuard);
        service = new ExpensePolicyServiceImpl(realTx, policyMapper, categoryMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(policyMapper.insert(any(ExpensePolicy.class))).thenAnswer(invocation -> {
            ExpensePolicy entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(policyMapper.update(isNull(), any())).thenReturn(1);
        when(policyMapper.selectCount(any())).thenReturn(0L);
    }

    private static ExpensePolicyUpsertRequest request() {
        ExpensePolicyUpsertRequest request = new ExpensePolicyUpsertRequest();
        request.setCompanyId(1L);
        request.setPolicyCode(" TRAVEL_POLICY ");
        request.setPolicyName(" 差旅费政策 ");
        request.setSourceDomain("gad");
        request.setMaxAmount(new BigDecimal("5000"));
        request.setCurrencyCode("cny");
        request.setRequiresInvoice(1);
        request.setRequiresReview(1);
        request.setAllowOverBudget(0);
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        request.setPolicyDescription(" 政策说明 ");
        return request;
    }

    private static ExpensePolicy policy(long id, long companyId, String status, int version) {
        ExpensePolicy policy = new ExpensePolicy();
        policy.setId(id);
        policy.setCompanyId(companyId);
        policy.setPolicyCode("TRAVEL_POLICY");
        policy.setPolicyName("差旅费政策");
        policy.setSourceDomain("GAD");
        policy.setMaxAmount(new BigDecimal("5000"));
        policy.setCurrencyCode("CNY");
        policy.setRequiresInvoice(1);
        policy.setRequiresReview(1);
        policy.setAllowOverBudget(0);
        policy.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        policy.setEffectiveTo(LocalDate.of(2026, 12, 31));
        policy.setPolicyVersion(version);
        policy.setPolicyStatus(status);
        policy.setPolicyDescription("政策说明");
        policy.setCreatedBy(7L);
        return policy;
    }

    private static ExpenseCategory category(long id, long companyId) {
        ExpenseCategory category = new ExpenseCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryName("差旅费");
        category.setStatus("ACTIVE");
        return category;
    }

    private static ExpensePolicyStatusRequest statusRequest(String status) {
        ExpensePolicyStatusRequest request = new ExpensePolicyStatusRequest();
        request.setStatus(status);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesFieldsDefaultsDraftVersionOne() {
        String id = service.create(request(), "k");
        assertEquals("2001", id);
        ArgumentCaptor<ExpensePolicy> captor = ArgumentCaptor.forClass(ExpensePolicy.class);
        verify(policyMapper).insert(captor.capture());
        ExpensePolicy saved = captor.getValue();
        assertEquals("TRAVEL_POLICY", saved.getPolicyCode());
        assertEquals("差旅费政策", saved.getPolicyName());
        assertEquals("GAD", saved.getSourceDomain());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(1, saved.getPolicyVersion());
        assertEquals("DRAFT", saved.getPolicyStatus());
        assertEquals("政策说明", saved.getPolicyDescription());
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_POLICY), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(ExpenseBaseConstants.BIZ_POLICY), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void create_withCategorySameCompany_ok() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L));
        ExpensePolicyUpsertRequest request = request();
        request.setCategoryId(10L);
        service.create(request, "k");
        ArgumentCaptor<ExpensePolicy> captor = ArgumentCaptor.forClass(ExpensePolicy.class);
        verify(policyMapper).insert(captor.capture());
        assertEquals(10L, captor.getValue().getCategoryId());
    }

    @Test
    void create_rejectsCategoryFromOtherCompany() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 2L));
        ExpensePolicyUpsertRequest request = request();
        request.setCategoryId(10L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("适用费用分类不存在或无权访问"));
        verify(policyMapper, never()).insert(any(ExpensePolicy.class));
    }

    @Test
    void create_rejectsDuplicateCodeAndVersion() {
        when(policyMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("费用政策编码及版本已存在"));
    }

    @Test
    void create_rejectsNonPositiveMaxAmount() {
        ExpensePolicyUpsertRequest request = request();
        request.setMaxAmount(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("单笔金额上限必须大于 0"));
    }

    @Test
    void create_rejectsInvalidCurrency() {
        ExpensePolicyUpsertRequest request = request();
        request.setCurrencyCode("CN1");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("适用币种必须为 3 位大写字母代码"));
    }

    @Test
    void create_rejectsInvertedDateRange() {
        ExpensePolicyUpsertRequest request = request();
        request.setEffectiveFrom(LocalDate.of(2026, 6, 1));
        request.setEffectiveTo(LocalDate.of(2026, 5, 31));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("失效日期不能早于生效日期"));
    }

    @Test
    void create_rejectsMissingEffectiveFrom() {
        ExpensePolicyUpsertRequest request = request();
        request.setEffectiveFrom(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("生效日期不能为空"));
    }

    @Test
    void create_rejectsInvalidFlag() {
        ExpensePolicyUpsertRequest request = request();
        request.setRequiresReview(2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("是否需要人工审核只能为 0 或 1"));
    }

    @Test
    void create_rejectsNonPositiveVersion() {
        ExpensePolicyUpsertRequest request = request();
        request.setPolicyVersion(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("政策版本必须为正整数"));
    }

    @Test
    void create_translatesDuplicateKeyRace() {
        when(policyMapper.insert(any(ExpensePolicy.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("费用政策编码及版本已存在"));
        verify(auditTrail, never()).logStatus(anyLong(), anyString(), anyLong(), anyString(),
                anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(2001L);
        assertEquals("2001", service.create(request(), "k"));
        verify(policyMapper, never()).insert(any(ExpensePolicy.class));
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNonDraftPolicy() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "ACTIVE", 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(2001L, request(), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用政策可修改，当前状态：ACTIVE"));
    }

    @Test
    void update_rejectsCodeChange() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        ExpensePolicyUpsertRequest request = request();
        request.setPolicyCode("OTHER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(2001L, request, "k"));
        assertTrue(ex.getMessage().contains("费用政策编码不允许修改"));
    }

    @Test
    void update_rejectsVersionChange() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        ExpensePolicyUpsertRequest request = request();
        request.setPolicyVersion(2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(2001L, request, "k"));
        assertTrue(ex.getMessage().contains("费用政策版本不允许修改，请通过升级版本接口处理"));
    }

    @Test
    void update_rejectsStatusChangeViaEdit() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        ExpensePolicyUpsertRequest request = request();
        request.setStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(2001L, request, "k"));
        assertTrue(ex.getMessage().contains("费用政策状态请通过状态变更接口维护"));
    }

    @Test
    void update_draftPolicy_okAndRecordsAudit() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        ExpensePolicyUpsertRequest request = request();
        request.setPolicyName("差旅费政策VIP");
        request.setPolicyVersion(1);
        service.update(2001L, request, "k");
        verify(policyMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_POLICY), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("UPDATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(ExpenseBaseConstants.BIZ_POLICY), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void update_casConflictThrows() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        when(policyMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(2001L, request(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void changeStatus_draftToActive_ok() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        service.changeStatus(1L, 2001L, statusRequest("active"), "k");
        verify(policyMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_POLICY), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("ACTIVE"), eq("STATUS_CHANGE"),
                eq(operator), anyString());
    }

    @Test
    void changeStatus_activeToInactive_ok() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "ACTIVE", 1));
        service.changeStatus(1L, 2001L, statusRequest("INACTIVE"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_POLICY), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("INACTIVE"), eq("STATUS_CHANGE"),
                eq(operator), anyString());
    }

    @Test
    void changeStatus_inactiveToActive_ok() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "INACTIVE", 1));
        service.changeStatus(1L, 2001L, statusRequest("ACTIVE"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_POLICY), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("INACTIVE"), eq("ACTIVE"), eq("STATUS_CHANGE"),
                eq(operator), anyString());
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "ACTIVE", 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 2001L, statusRequest("ACTIVE"), "k"));
        assertTrue(ex.getMessage().contains("无需重复操作"));
    }

    @Test
    void changeStatus_rejectsDraftToInactive() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 2001L, statusRequest("INACTIVE"), "k"));
        assertTrue(ex.getMessage().contains("费用政策状态不允许从 DRAFT 变更为 INACTIVE"));
    }

    @Test
    void changeStatus_rejectsInvalidTargetStatus() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 2001L, statusRequest("CLOSED"), "k"));
        assertTrue(ex.getMessage().contains("费用政策状态不正确：CLOSED"));
    }

    @Test
    void changeStatus_rejectsCompanyMismatch() {
        ExpensePolicyStatusRequest request = statusRequest("ACTIVE");
        request.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 2001L, request, "k"));
        assertTrue(ex.getMessage().contains("请求体公司ID与路径公司ID不一致"));
    }

    @Test
    void changeStatus_casConflictThrows() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        when(policyMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 2001L, statusRequest("ACTIVE"), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    // ------------------------------------------------------------ 版本升级

    @Test
    void newVersion_fromActiveCopiesToDraftNextVersion() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "ACTIVE", 1));
        String newId = service.newVersion(1L, 2001L, new ExpensePolicyVersionRequest(), "k");
        assertEquals("2001", newId);
        ArgumentCaptor<ExpensePolicy> captor = ArgumentCaptor.forClass(ExpensePolicy.class);
        verify(policyMapper).insert(captor.capture());
        ExpensePolicy created = captor.getValue();
        assertEquals(2, created.getPolicyVersion());
        assertEquals("DRAFT", created.getPolicyStatus());
        assertEquals("TRAVEL_POLICY", created.getPolicyCode());
        assertEquals("差旅费政策", created.getPolicyName());
        assertEquals(2L, created.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBaseConstants.BIZ_POLICY), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("NEW_VERSION"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(ExpenseBaseConstants.BIZ_POLICY), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void newVersion_fromInactive_ok() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "INACTIVE", 3));
        service.newVersion(1L, 2001L, new ExpensePolicyVersionRequest(), "k");
        ArgumentCaptor<ExpensePolicy> captor = ArgumentCaptor.forClass(ExpensePolicy.class);
        verify(policyMapper).insert(captor.capture());
        assertEquals(4, captor.getValue().getPolicyVersion());
        assertEquals("DRAFT", captor.getValue().getPolicyStatus());
    }

    @Test
    void newVersion_rejectsDraftPolicy() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "DRAFT", 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.newVersion(1L, 2001L, new ExpensePolicyVersionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅已生效(ACTIVE)或已停用(INACTIVE)的费用政策允许升级版本"));
        verify(policyMapper, never()).insert(any(ExpensePolicy.class));
    }

    @Test
    void newVersion_translatesDuplicateKeyRace() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 1L, "ACTIVE", 1));
        when(policyMapper.insert(any(ExpensePolicy.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.newVersion(1L, 2001L, new ExpensePolicyVersionRequest(), "k"));
        assertTrue(ex.getMessage().contains("费用政策版本已存在"));
    }

    @Test
    void newVersion_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(2002L);
        assertEquals("2002", service.newVersion(1L, 2001L, new ExpensePolicyVersionRequest(), "k"));
        verify(policyMapper, never()).insert(any(ExpensePolicy.class));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_rejectsCrossCompanyAccess() {
        when(policyMapper.selectById(2001L)).thenReturn(policy(2001L, 2L, "DRAFT", 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 2001L));
        assertTrue(ex.getMessage().contains("费用政策不存在或无权访问"));
    }

    @Test
    void page_mapsRecordsToVO() {
        ExpensePolicy entity = policy(2001L, 1L, "ACTIVE", 2);
        Page<ExpensePolicy> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(entity));
        when(policyMapper.selectPage(any(), any())).thenReturn(page);
        ExpensePolicyQuery query = new ExpensePolicyQuery();
        query.setCompanyId(1L);
        query.setStatus("active");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        ExpensePolicyVO vo = result.getRecords().get(0);
        assertEquals("2001", vo.getId());
        assertEquals("TRAVEL_POLICY", vo.getPolicyCode());
        assertEquals("ACTIVE", vo.getPolicyStatus());
        assertEquals(2, vo.getPolicyVersion());
    }
}
