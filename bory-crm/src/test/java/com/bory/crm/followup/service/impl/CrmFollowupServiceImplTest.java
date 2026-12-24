package com.bory.crm.followup.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.followup.domain.CrmCustomerActivity;
import com.bory.crm.followup.domain.CrmCustomerActivityContact;
import com.bory.crm.followup.domain.CrmCustomerActivityEmployee;
import com.bory.crm.followup.domain.CrmFollowupPlan;
import com.bory.crm.followup.dto.CrmFollowupDtos;
import com.bory.crm.followup.mapper.CrmCustomerActivityContactMapper;
import com.bory.crm.followup.mapper.CrmCustomerActivityEmployeeMapper;
import com.bory.crm.followup.mapper.CrmCustomerActivityMapper;
import com.bory.crm.followup.mapper.CrmFollowupPlanMapper;
import com.bory.crm.followup.vo.CrmCustomerActivityVO;
import com.bory.crm.followup.vo.CrmFollowupPlanVO;
import com.bory.crm.followup.vo.CrmTimelineItemVO;

class CrmFollowupServiceImplTest
{
    private CrmFollowupPlanMapper planMapper;
    private CrmCustomerActivityMapper activityMapper;
    private CrmCustomerActivityContactMapper activityContactMapper;
    private CrmCustomerActivityEmployeeMapper activityEmployeeMapper;
    private CrmCustomerMapper customerMapper;
    private CrmCustomerContactMapper customerContactMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmEmployeeValidator employeeValidator;
    private CrmNumberService numberService;
    private CrmFollowupServiceImpl service;

    // 锚定次日：VO 的 overdue 用 LocalDateTime.now() 计算，固定当日时刻会在跨过 10:00 后让断言翻转
    private final LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);
    private final LocalDateTime end = start.plusHours(1);

    @BeforeEach
    void setUp()
    {
        planMapper = mock(CrmFollowupPlanMapper.class);
        activityMapper = mock(CrmCustomerActivityMapper.class);
        activityContactMapper = mock(CrmCustomerActivityContactMapper.class);
        activityEmployeeMapper = mock(CrmCustomerActivityEmployeeMapper.class);
        customerMapper = mock(CrmCustomerMapper.class);
        customerContactMapper = mock(CrmCustomerContactMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        employeeValidator = mock(CrmEmployeeValidator.class);
        numberService = mock(CrmNumberService.class);
        when(companyContext.currentCompanyId()).thenReturn(1L);
        when(numberService.next(eq("CRM_FOLLOWUP_PLAN"), anyLong())).thenReturn("CRM-FP-202612-000001");
        when(numberService.next(eq("CRM_CUSTOMER_ACTIVITY"), anyLong())).thenReturn("CRM-CA-202612-000001");
        when(planMapper.updateById(any(CrmFollowupPlan.class))).thenReturn(1);
        when(activityMapper.updateById(any(CrmCustomerActivity.class))).thenReturn(1);
        when(activityContactMapper.insert(any(CrmCustomerActivityContact.class))).thenReturn(1);
        when(activityEmployeeMapper.insert(any(CrmCustomerActivityEmployee.class))).thenReturn(1);
        service = new CrmFollowupServiceImpl(planMapper, activityMapper, activityContactMapper,
                activityEmployeeMapper, customerMapper, customerContactMapper, companyContext, dataScopeSupport,
                employeeValidator, numberService);
    }

    @Test
    void createPlanInitializesPendingFieldsAndNumber()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        AtomicReference<CrmFollowupPlan> inserted = new AtomicReference<>();
        when(planMapper.insert(any(CrmFollowupPlan.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(planMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());

        var vo = service.createPlan(planRequest(10L, 70L, 500L, " VISIT ", start, end, null, null, " HIGH ",
                " 备注内容 ", " 备注 ", null), 99L);
        CrmFollowupPlan saved = inserted.get();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("PENDING", saved.getPlanStatus());
        assertEquals("CRM-FP-202612-000001", saved.getPlanNo());
        assertEquals("VISIT", saved.getPlanType());
        assertEquals("HIGH", saved.getPriority());
        assertEquals(1, saved.getRemindEnabled());
        assertEquals(start, saved.getPlannedStartAt());
        assertEquals(end, saved.getPlannedEndAt());
        assertEquals("备注", saved.getRemarks());
        assertEquals("备注内容", saved.getPlanContent());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(70L, saved.getContactId());
        verify(employeeValidator).requireActiveEmployee(500L, "计划负责人");
        assertEquals("CRM-FP-202612-000001", vo.planNo());
        assertEquals("客户10", vo.customerName());
        assertFalse(vo.overdue());
        assertNull(saved.getStartedAt());
    }

    @Test
    void createPlanDefaultsPriorityAndClearsRemindWhenDisabled()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        AtomicReference<CrmFollowupPlan> inserted = new AtomicReference<>();
        when(planMapper.insert(any(CrmFollowupPlan.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(planMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());

        service.createPlan(planRequest(10L, null, 500L, "CALL", start, null, 0, start.minusHours(1), null,
                null, null, null), 99L);
        CrmFollowupPlan saved = inserted.get();
        assertEquals("NORMAL", saved.getPriority());
        assertEquals(0, saved.getRemindEnabled());
        assertNull(saved.getRemindAt());
    }

    @Test
    void createPlanRejectsContactOfAnotherCustomer()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 11L, 1L));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, 70L, 500L, "VISIT", start, null, null, null, null,
                        null, null, null), 99L));
        assertEquals("联系人不存在或不属于该客户", e.getMessage());
        verify(planMapper, never()).insert(any(CrmFollowupPlan.class));
    }

    @Test
    void createPlanRejectsEndBeforeStartAndInvalidType()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        ServiceException timeError = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, null, 500L, "VISIT", start, start.minusMinutes(1), null,
                        null, null, null, null, null), 99L));
        assertEquals("计划结束时间不能早于计划开始时间", timeError.getMessage());

        ServiceException typeError = assertThrows(ServiceException.class,
                () -> service.createPlan(planRequest(10L, null, 500L, "FLY", start, null, null, null, null, null,
                        null, null), 99L));
        assertEquals("计划类型不合法", typeError.getMessage());
        verify(numberService, never()).next(eq("CRM_FOLLOWUP_PLAN"), anyLong());
    }

    @Test
    void startPlanTransitionsPendingToInProgress()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);
        var vo = service.startPlan(1L, 99L);
        assertEquals("IN_PROGRESS", plan.getPlanStatus());
        assertNotNull(plan.getStartedAt());
        assertEquals(99L, plan.getUpdateBy());
        assertNotNull(plan.getUpdateTime());
        assertEquals("IN_PROGRESS", vo.planStatus());
    }

    @Test
    void startPlanRejectsNonPendingStates()
    {
        CrmFollowupPlan running = plan(1L, 10L, "IN_PROGRESS");
        when(planMapper.selectById(1L)).thenReturn(running);
        assertEquals("跟进计划已在处理中",
                assertThrows(ServiceException.class, () -> service.startPlan(1L, 99L)).getMessage());

        CrmFollowupPlan done = plan(2L, 10L, "COMPLETED");
        when(planMapper.selectById(2L)).thenReturn(done);
        assertEquals("当前计划状态不允许开始处理",
                assertThrows(ServiceException.class, () -> service.startPlan(2L, 99L)).getMessage());
        verify(planMapper, never()).updateById(any(CrmFollowupPlan.class));
    }

    @Test
    void updatePlanChecksStatusCustomerAndVersion()
    {
        CrmFollowupPlan done = plan(1L, 10L, "COMPLETED");
        when(planMapper.selectById(1L)).thenReturn(done);
        assertEquals("已完成或已取消的计划不允许修改",
                assertThrows(ServiceException.class, () -> service.updatePlan(1L,
                        planRequest(10L, null, 500L, "VISIT", start, null, null, null, null, null, null, null),
                        99L)).getMessage());

        CrmFollowupPlan pending = plan(2L, 10L, "PENDING");
        pending.setVersion(2);
        when(planMapper.selectById(2L)).thenReturn(pending);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.updatePlan(2L,
                planRequest(10L, null, 500L, "VISIT", start, null, null, null, null, null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());

        ServiceException stale = assertThrows(ServiceException.class, () -> service.updatePlan(2L,
                planRequest(10L, null, 500L, "VISIT", start, null, null, null, null, null, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());

        ServiceException customerChanged = assertThrows(ServiceException.class, () -> service.updatePlan(2L,
                planRequest(11L, null, 500L, "VISIT", start, null, null, null, null, null, null, 2), 99L));
        assertEquals("不能修改跟进计划所属客户", customerChanged.getMessage());
        verify(planMapper, never()).updateById(any(CrmFollowupPlan.class));
    }

    @Test
    void updatePlanPersistsEditableFieldsKeepingStatus()
    {
        CrmFollowupPlan pending = plan(2L, 10L, "PENDING");
        pending.setVersion(2);
        when(planMapper.selectById(2L)).thenReturn(pending);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        service.updatePlan(2L, planRequest(10L, null, 501L, "MEETING", start.plusDays(1), null, 0, start, " LOW ",
                "新内容", "新备注", 2), 99L);
        assertEquals("MEETING", pending.getPlanType());
        assertEquals("新标题", pending.getPlanTitle());
        assertEquals(501L, pending.getOwnerEmployeeId());
        assertEquals("LOW", pending.getPriority());
        assertEquals(0, pending.getRemindEnabled());
        assertNull(pending.getRemindAt());
        assertEquals("新内容", pending.getPlanContent());
        assertEquals("PENDING", pending.getPlanStatus());
        assertEquals(99L, pending.getUpdateBy());
        verify(planMapper).updateById(pending);
    }

    @Test
    void completePlanRequiresActivityWhenNoneLinked()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);
        when(activityMapper.countNormalByPlan(1L, 1L)).thenReturn(0);
        ServiceException e = assertThrows(ServiceException.class, () -> service.completePlan(1L, null, 99L));
        assertEquals("完成计划必须关联或新增活动记录", e.getMessage());
        verify(planMapper, never()).updateById(any(CrmFollowupPlan.class));
    }

    @Test
    void completePlanSucceedsWhenNormalActivityAlreadyLinked()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);
        when(activityMapper.countNormalByPlan(1L, 1L)).thenReturn(1);
        var vo = service.completePlan(1L, null, 99L);
        assertEquals("COMPLETED", plan.getPlanStatus());
        assertNotNull(plan.getCompletedAt());
        assertEquals(99L, plan.getUpdateBy());
        assertEquals("COMPLETED", vo.planStatus());
    }

    @Test
    void completePlanLinksExistingActivityFromSameCustomer()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);
        CrmCustomerActivity activity = activity(50L, 10L, "NORMAL");
        when(activityMapper.selectById(50L)).thenReturn(activity);

        var vo = service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(50L, null), 99L);
        assertEquals(1L, activity.getFollowupPlanId());
        assertEquals(99L, activity.getUpdateBy());
        assertEquals("COMPLETED", plan.getPlanStatus());
        verify(activityMapper).updateById(activity);
        assertEquals("COMPLETED", vo.planStatus());
    }

    @Test
    void completePlanRejectsExistingActivityOfOtherCustomerVoidedOrOtherPlan()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);

        CrmCustomerActivity otherCustomer = activity(50L, 11L, "NORMAL");
        when(activityMapper.selectById(50L)).thenReturn(otherCustomer);
        assertEquals("活动与跟进计划的客户不一致", assertThrows(ServiceException.class,
                () -> service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(50L, null), 99L))
                .getMessage());

        CrmCustomerActivity voided = activity(51L, 10L, "VOIDED");
        when(activityMapper.selectById(51L)).thenReturn(voided);
        assertEquals("作废活动不能用于完成计划", assertThrows(ServiceException.class,
                () -> service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(51L, null), 99L))
                .getMessage());

        CrmCustomerActivity linkedOther = activity(52L, 10L, "NORMAL");
        linkedOther.setFollowupPlanId(2L);
        when(activityMapper.selectById(52L)).thenReturn(linkedOther);
        assertEquals("活动已关联其他跟进计划", assertThrows(ServiceException.class,
                () -> service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(52L, null), 99L))
                .getMessage());

        assertEquals("活动记录不存在", assertThrows(ServiceException.class,
                () -> service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(53L, null), 99L))
                .getMessage());
        verify(planMapper, never()).updateById(any(CrmFollowupPlan.class));
    }

    @Test
    void completePlanCreatesNewActivityInSameTransactionAndDerivesOwnerFromPlan()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        AtomicReference<CrmCustomerActivity> insertedActivity = new AtomicReference<>();
        when(activityMapper.insert(any(CrmCustomerActivity.class))).thenAnswer(inv -> {
            insertedActivity.set(inv.getArgument(0));
            return 1;
        });
        CrmFollowupDtos.ActivitySaveRequest actReq = activityRequest(10L, null, null,
                List.of(new CrmFollowupDtos.ActivityContactInput(70L, null, 1)),
                List.of(new CrmFollowupDtos.ActivityEmployeeInput(501L, "ASSISTANT")), null);

        var vo = service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(null, actReq), 99L);
        CrmCustomerActivity saved = insertedActivity.get();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getFollowupPlanId());
        assertEquals(500L, saved.getOwnerEmployeeId());
        assertEquals(100L, saved.getDeptId());
        assertEquals("NORMAL", saved.getActivityStatus());
        assertEquals("CRM-CA-202612-000001", saved.getActivityNo());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertEquals("0", saved.getDelFlag());
        assertEquals("COMPLETED", plan.getPlanStatus());
        assertNotNull(plan.getCompletedAt());

        ArgumentCaptor<CrmCustomerActivityContact> contactCaptor =
                ArgumentCaptor.forClass(CrmCustomerActivityContact.class);
        verify(activityContactMapper).insert(contactCaptor.capture());
        assertEquals("ATTENDEE", contactCaptor.getValue().getParticipantRole());
        assertEquals(1, contactCaptor.getValue().getIsPrimary());
        assertEquals(saved.getId(), contactCaptor.getValue().getActivityId());
        ArgumentCaptor<CrmCustomerActivityEmployee> employeeCaptor =
                ArgumentCaptor.forClass(CrmCustomerActivityEmployee.class);
        verify(activityEmployeeMapper).insert(employeeCaptor.capture());
        assertEquals("ASSISTANT", employeeCaptor.getValue().getParticipantRole());
        verify(customerMapper).touchLastActivity(eq(10L), eq(1L), eq(start), eq(99L));
        verify(employeeValidator).requireActiveEmployee(501L, "参与员工");
        assertEquals("COMPLETED", vo.planStatus());
    }

    @Test
    void completePlanRejectsBothActivityInputsAndCustomerMismatch()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        CrmFollowupDtos.ActivitySaveRequest actReq = activityRequest(10L, null, 500L, null, null, null);
        assertEquals("不能同时选择已有活动与新增活动", assertThrows(ServiceException.class,
                () -> service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(50L, actReq), 99L))
                .getMessage());

        CrmFollowupDtos.ActivitySaveRequest otherCustomer = activityRequest(11L, null, 500L, null, null, null);
        assertEquals("活动与跟进计划的客户不一致", assertThrows(ServiceException.class,
                () -> service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(null, otherCustomer), 99L))
                .getMessage());

        CrmFollowupDtos.ActivitySaveRequest otherPlan = activityRequest(10L, 99L, 500L, null, null, null);
        assertEquals("活动关联的跟进计划与当前计划不一致", assertThrows(ServiceException.class,
                () -> service.completePlan(1L, new CrmFollowupDtos.PlanCompleteRequest(null, otherPlan), 99L))
                .getMessage());
        verify(planMapper, never()).updateById(any(CrmFollowupPlan.class));
    }

    @Test
    void cancelPlanRequiresReasonAndOnlyFromOpenStates()
    {
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        when(planMapper.selectById(1L)).thenReturn(plan);
        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancelPlan(1L, new CrmFollowupDtos.PlanCancelRequest("  "), 99L)).getMessage());

        var vo = service.cancelPlan(1L, new CrmFollowupDtos.PlanCancelRequest(" 客户取消 "), 99L);
        assertEquals("CANCELLED", plan.getPlanStatus());
        assertEquals("客户取消", plan.getCancelReason());
        assertNotNull(plan.getCancelledAt());
        assertEquals(99L, plan.getUpdateBy());
        assertEquals("CANCELLED", vo.planStatus());

        CrmFollowupPlan completed = plan(2L, 10L, "COMPLETED");
        when(planMapper.selectById(2L)).thenReturn(completed);
        assertEquals("已完成的计划不允许取消", assertThrows(ServiceException.class,
                () -> service.cancelPlan(2L, new CrmFollowupDtos.PlanCancelRequest("原因"), 99L)).getMessage());

        CrmFollowupPlan cancelled = plan(3L, 10L, "CANCELLED");
        when(planMapper.selectById(3L)).thenReturn(cancelled);
        assertEquals("跟进计划已取消", assertThrows(ServiceException.class,
                () -> service.cancelPlan(3L, new CrmFollowupDtos.PlanCancelRequest("原因"), 99L)).getMessage());
    }

    @Test
    void createActivityPersistsRelationsAndTouchesCustomer()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        AtomicReference<CrmCustomerActivity> inserted = new AtomicReference<>();
        when(activityMapper.insert(any(CrmCustomerActivity.class))).thenAnswer(inv -> {
            inserted.set(inv.getArgument(0));
            return 1;
        });
        when(activityMapper.selectById(anyLong())).thenAnswer(inv -> inserted.get());
        CrmFollowupDtos.ActivitySaveRequest request = activityRequest(10L, null, 500L,
                List.of(new CrmFollowupDtos.ActivityContactInput(70L, "PRIMARY", 1)),
                List.of(new CrmFollowupDtos.ActivityEmployeeInput(501L, null)), null);

        CrmCustomerActivityVO vo = service.createActivity(request, 99L);
        CrmCustomerActivity saved = inserted.get();
        assertEquals("CRM-CA-202612-000001", saved.getActivityNo());
        assertEquals("NORMAL", saved.getActivityStatus());
        assertNull(saved.getVoidReason());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(500L, saved.getOwnerEmployeeId());
        assertEquals("OUTBOUND", saved.getActivityDirection());
        assertEquals("活动主题", saved.getSubject());
        assertEquals("活动内容", saved.getActivityContent());
        verify(customerMapper).touchLastActivity(eq(10L), eq(1L), eq(start), eq(99L));
        ArgumentCaptor<CrmCustomerActivityContact> contactCaptor =
                ArgumentCaptor.forClass(CrmCustomerActivityContact.class);
        verify(activityContactMapper).insert(contactCaptor.capture());
        assertEquals("PRIMARY", contactCaptor.getValue().getParticipantRole());
        assertEquals(1, contactCaptor.getValue().getIsPrimary());
        ArgumentCaptor<CrmCustomerActivityEmployee> employeeCaptor =
                ArgumentCaptor.forClass(CrmCustomerActivityEmployee.class);
        verify(activityEmployeeMapper).insert(employeeCaptor.capture());
        assertEquals("ATTENDEE", employeeCaptor.getValue().getParticipantRole());
        assertEquals(saved.getId(), employeeCaptor.getValue().getActivityId());
        assertEquals("客户10", vo.customerName());
    }

    @Test
    void createActivityRejectsInvalidParticipantsAndPlans()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        when(customerContactMapper.selectById(71L)).thenReturn(contact(71L, 10L, 1L));

        CrmFollowupDtos.ActivitySaveRequest duplicate = activityRequest(10L, null, 500L,
                List.of(new CrmFollowupDtos.ActivityContactInput(70L, null, 0),
                        new CrmFollowupDtos.ActivityContactInput(70L, null, 0)),
                null, null);
        assertEquals("参与联系人不能重复", assertThrows(ServiceException.class,
                () -> service.createActivity(duplicate, 99L)).getMessage());

        CrmFollowupDtos.ActivitySaveRequest twoPrimary = activityRequest(10L, null, 500L,
                List.of(new CrmFollowupDtos.ActivityContactInput(70L, null, 1),
                        new CrmFollowupDtos.ActivityContactInput(71L, null, 1)),
                null, null);
        assertEquals("一次活动只能指定一名主要联系人", assertThrows(ServiceException.class,
                () -> service.createActivity(twoPrimary, 99L)).getMessage());

        when(customerContactMapper.selectById(72L)).thenReturn(contact(72L, 11L, 1L));
        CrmFollowupDtos.ActivitySaveRequest foreignContact = activityRequest(10L, null, 500L,
                List.of(new CrmFollowupDtos.ActivityContactInput(72L, null, 0)), null, null);
        assertEquals("联系人不存在或不属于该客户", assertThrows(ServiceException.class,
                () -> service.createActivity(foreignContact, 99L)).getMessage());

        doThrow(new ServiceException("参与员工不存在或无效")).when(employeeValidator)
                .requireActiveEmployee(999L, "参与员工");
        CrmFollowupDtos.ActivitySaveRequest invalidEmployee = activityRequest(10L, null, 500L, null,
                List.of(new CrmFollowupDtos.ActivityEmployeeInput(999L, null)), null);
        assertEquals("参与员工不存在或无效", assertThrows(ServiceException.class,
                () -> service.createActivity(invalidEmployee, 99L)).getMessage());

        CrmFollowupPlan cancelledPlan = plan(80L, 10L, "CANCELLED");
        when(planMapper.selectById(80L)).thenReturn(cancelledPlan);
        assertEquals("已取消的跟进计划不能关联活动", assertThrows(ServiceException.class,
                () -> service.createActivity(activityRequest(10L, 80L, 500L, null, null, null), 99L))
                .getMessage());

        CrmFollowupPlan otherCustomerPlan = plan(81L, 11L, "PENDING");
        when(planMapper.selectById(81L)).thenReturn(otherCustomerPlan);
        assertEquals("活动与跟进计划的客户不一致", assertThrows(ServiceException.class,
                () -> service.createActivity(activityRequest(10L, 81L, 500L, null, null, null), 99L))
                .getMessage());
        verify(activityMapper, never()).insert(any(CrmCustomerActivity.class));
    }

    @Test
    void createActivityRequiresOwnerWhenNoPlanAndValidatesTimes()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        assertEquals("活动负责人不能为空", assertThrows(ServiceException.class,
                () -> service.createActivity(activityRequest(10L, null, null, null, null, null), 99L))
                .getMessage());

        CrmFollowupDtos.ActivitySaveRequest badTime = new CrmFollowupDtos.ActivitySaveRequest(10L, null, 500L,
                100L, "VISIT", "OUTBOUND", "主题", start, start.minusMinutes(1), 30, null, "内容", null, null,
                null, null, null, null);
        assertEquals("活动结束时间不能早于活动开始时间", assertThrows(ServiceException.class,
                () -> service.createActivity(badTime, 99L)).getMessage());

        CrmFollowupDtos.ActivitySaveRequest negativeDuration = new CrmFollowupDtos.ActivitySaveRequest(10L, null,
                500L, 100L, "VISIT", null, "主题", start, null, -1, null, "内容", null, null, null, null, null,
                null);
        assertEquals("活动时长不能为负数", assertThrows(ServiceException.class,
                () -> service.createActivity(negativeDuration, 99L)).getMessage());
        verify(activityMapper, never()).insert(any(CrmCustomerActivity.class));
    }

    @Test
    void updateActivityRejectsVoidedStaleVersionAndCustomerChange()
    {
        CrmCustomerActivity voided = activity(50L, 10L, "VOIDED");
        when(activityMapper.selectById(50L)).thenReturn(voided);
        assertEquals("作废活动不允许修改", assertThrows(ServiceException.class,
                () -> service.updateActivity(50L, activityRequest(10L, null, 500L, null, null, 1), 99L))
                .getMessage());

        CrmCustomerActivity normal = activity(51L, 10L, "NORMAL");
        normal.setVersion(2);
        when(activityMapper.selectById(51L)).thenReturn(normal);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.updateActivity(51L, activityRequest(10L, null, 500L, null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.updateActivity(51L, activityRequest(10L, null, 500L, null, null, 1), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());

        assertEquals("不能修改活动所属客户", assertThrows(ServiceException.class,
                () -> service.updateActivity(51L, activityRequest(11L, null, 500L, null, null, 2), 99L))
                .getMessage());
        verify(activityMapper, never()).updateById(any(CrmCustomerActivity.class));
    }

    @Test
    void updateActivityRebuildsRelationsPhysicallyAndUnbindsPlan()
    {
        CrmCustomerActivity existing = activity(52L, 10L, "NORMAL");
        existing.setVersion(2);
        existing.setFollowupPlanId(1L);
        when(activityMapper.selectById(52L)).thenReturn(existing);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        LocalDateTime newStart = start.plusDays(2);

        CrmFollowupDtos.ActivitySaveRequest request = new CrmFollowupDtos.ActivitySaveRequest(10L, null, 501L, 100L,
                "CALL", "INBOUND", "更新主题", newStart, null, 15, "电话", "更新内容", "结果", "下一步",
                newStart.plusDays(1), List.of(new CrmFollowupDtos.ActivityContactInput(70L, null, 1)),
                List.of(), 2);
        service.updateActivity(52L, request, 99L);

        assertNull(existing.getFollowupPlanId());
        assertEquals(501L, existing.getOwnerEmployeeId());
        assertEquals("CALL", existing.getActivityType());
        assertEquals("INBOUND", existing.getActivityDirection());
        assertEquals("更新主题", existing.getSubject());
        assertEquals(newStart, existing.getActivityStartAt());
        assertEquals("更新内容", existing.getActivityContent());
        assertEquals(99L, existing.getUpdateBy());
        verify(activityMapper).updateById(existing);
        verify(activityContactMapper).deleteByActivity(52L, 1L);
        verify(activityContactMapper).insert(any(CrmCustomerActivityContact.class));
        verify(activityEmployeeMapper).deleteByActivity(52L, 1L);
        verify(customerMapper).touchLastActivity(eq(10L), eq(1L), eq(newStart), eq(99L));
        verify(employeeValidator).requireActiveEmployee(501L, "活动负责人");
    }

    @Test
    void voidActivityRequiresReasonAndNeverDeletes()
    {
        CrmCustomerActivity existing = activity(60L, 10L, "NORMAL");
        when(activityMapper.selectById(60L)).thenReturn(existing);
        assertEquals("作废原因不能为空", assertThrows(ServiceException.class,
                () -> service.voidActivity(60L, new CrmFollowupDtos.VoidRequest(" "), 99L)).getMessage());

        var vo = service.voidActivity(60L, new CrmFollowupDtos.VoidRequest(" 重复录入 "), 99L);
        assertEquals("VOIDED", existing.getActivityStatus());
        assertEquals("重复录入", existing.getVoidReason());
        assertEquals(99L, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertEquals("VOIDED", vo.activityStatus());
        verify(activityMapper).updateById(existing);
        verify(activityMapper, never()).deleteById(anyLong());
        verify(activityContactMapper, never()).deleteByActivity(anyLong(), anyLong());
        verify(activityEmployeeMapper, never()).deleteByActivity(anyLong(), anyLong());

        assertEquals("活动记录已作废", assertThrows(ServiceException.class,
                () -> service.voidActivity(60L, new CrmFollowupDtos.VoidRequest("再次作废"), 99L)).getMessage());
    }

    @Test
    void timelineMergesPlansAndActivitiesDescendingAndAppliesLimit()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        CrmFollowupPlan plan = plan(1L, 10L, "PENDING");
        plan.setPlannedStartAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        CrmCustomerActivity activity = activity(2L, 10L, "NORMAL");
        activity.setActivityStartAt(LocalDateTime.of(2026, 12, 21, 10, 0));
        when(planMapper.selectList(any())).thenReturn(List.of(plan));
        when(activityMapper.selectList(any())).thenReturn(List.of(activity));
        when(activityContactMapper.selectList(any())).thenReturn(List.of());
        when(activityEmployeeMapper.selectList(any())).thenReturn(List.of());

        List<CrmTimelineItemVO> all = service.timeline(10L, null);
        assertEquals(2, all.size());
        assertEquals(CrmTimelineItemVO.TYPE_ACTIVITY, all.get(0).itemType());
        assertEquals(CrmTimelineItemVO.TYPE_PLAN, all.get(1).itemType());
        assertEquals(2L, all.get(0).itemId());
        assertTrue(all.get(0).occurredAt().isAfter(all.get(1).occurredAt()));
        assertEquals("客户10", all.get(0).activity().customerName());
        assertEquals("客户10", all.get(1).plan().customerName());

        List<CrmTimelineItemVO> limited = service.timeline(10L, 1);
        assertEquals(1, limited.size());
        assertEquals(CrmTimelineItemVO.TYPE_ACTIVITY, limited.get(0).itemType());

        assertEquals(2, service.timeline(10L, 0).size());
        assertEquals(2, service.timeline(10L, 5000).size());
        verify(dataScopeSupport, times(4)).assertAccessible(eq(1L), eq(100L), eq(200L),
                eq("crm:customer:list"));
    }

    @Test
    void pageQueriesInjectDataScopeAliasAndFillLookups()
    {
        CrmFollowupDtos.PlanQuery planQuery = new CrmFollowupDtos.PlanQuery();
        Page<CrmFollowupPlan> planPage = new Page<>(1, 10, 1);
        planPage.setRecords(List.of(plan(1L, 10L, "PENDING")));
        when(planMapper.selectPlanPage(any(), eq(planQuery), eq(1L))).thenReturn(planPage);
        when(customerMapper.selectBatchIds(any())).thenReturn(List.of(customer(10L)));
        var plans = service.pagePlans(new Page<>(1, 10), planQuery);
        verify(dataScopeSupport).applyListScope(planQuery, "p", "crm:customer:list");
        assertEquals("客户10", plans.getRecords().get(0).customerName());
        assertEquals(1L, plans.getTotal());

        CrmFollowupDtos.ActivityQuery activityQuery = new CrmFollowupDtos.ActivityQuery();
        Page<CrmCustomerActivity> activityPage = new Page<>(1, 10, 1);
        activityPage.setRecords(List.of(activity(2L, 10L, "NORMAL")));
        when(activityMapper.selectActivityPage(any(), eq(activityQuery), eq(1L))).thenReturn(activityPage);
        CrmCustomerActivityContact relation = new CrmCustomerActivityContact();
        relation.setId(30L);
        relation.setActivityId(2L);
        relation.setContactId(70L);
        relation.setParticipantRole("PRIMARY");
        relation.setIsPrimary(1);
        when(activityContactMapper.selectList(any())).thenReturn(List.of(relation));
        when(activityEmployeeMapper.selectList(any())).thenReturn(List.of());
        var activities = service.pageActivities(new Page<>(1, 10), activityQuery);
        verify(dataScopeSupport).applyListScope(activityQuery, "a", "crm:customer:list");
        CrmCustomerActivityVO activityVO = activities.getRecords().get(0);
        assertEquals("客户10", activityVO.customerName());
        assertEquals(1, activityVO.contacts().size());
        assertEquals(70L, activityVO.contacts().get(0).contactId());
        assertTrue(activityVO.employees().isEmpty());
    }

    private static CrmCustomer customer(Long id)
    {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(id);
        customer.setCompanyId(1L);
        customer.setCustomerName("客户" + id);
        customer.setDeptId(100L);
        customer.setOwnerEmployeeId(200L);
        return customer;
    }

    private static CrmCustomerContact contact(Long id, Long customerId, Long companyId)
    {
        CrmCustomerContact contact = new CrmCustomerContact();
        contact.setId(id);
        contact.setCustomerId(customerId);
        contact.setCompanyId(companyId);
        contact.setContactName("联系人" + id);
        return contact;
    }

    private static CrmFollowupPlan plan(Long id, Long customerId, String status)
    {
        CrmFollowupPlan plan = new CrmFollowupPlan();
        plan.setId(id);
        plan.setCompanyId(1L);
        plan.setCustomerId(customerId);
        plan.setDeptId(100L);
        plan.setOwnerEmployeeId(500L);
        plan.setPlanStatus(status);
        plan.setVersion(1);
        plan.setPlanNo("CRM-FP-202612-000001");
        plan.setPlannedStartAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        return plan;
    }

    private static CrmCustomerActivity activity(Long id, Long customerId, String status)
    {
        CrmCustomerActivity activity = new CrmCustomerActivity();
        activity.setId(id);
        activity.setCompanyId(1L);
        activity.setCustomerId(customerId);
        activity.setDeptId(100L);
        activity.setOwnerEmployeeId(500L);
        activity.setActivityStatus(status);
        activity.setVersion(1);
        activity.setActivityNo("CRM-CA-202612-000001");
        activity.setActivityStartAt(LocalDateTime.of(2026, 12, 21, 10, 0));
        return activity;
    }

    private CrmFollowupDtos.PlanSaveRequest planRequest(Long customerId, Long contactId, Long ownerEmployeeId,
            String planType, LocalDateTime plannedStartAt, LocalDateTime plannedEndAt, Integer remindEnabled,
            LocalDateTime remindAt, String priority, String planContent, String remarks, Integer version)
    {
        return new CrmFollowupDtos.PlanSaveRequest(customerId, contactId, ownerEmployeeId, 100L, null, planType,
                " 新标题 ", plannedStartAt, plannedEndAt, remindEnabled, remindAt, priority, planContent, remarks,
                version);
    }

    private CrmFollowupDtos.ActivitySaveRequest activityRequest(Long customerId, Long followupPlanId,
            Long ownerEmployeeId, List<CrmFollowupDtos.ActivityContactInput> contacts,
            List<CrmFollowupDtos.ActivityEmployeeInput> employees, Integer version)
    {
        return new CrmFollowupDtos.ActivitySaveRequest(customerId, followupPlanId, ownerEmployeeId, 100L, "VISIT",
                "OUTBOUND", "活动主题", start, end, 60, "会议室", "活动内容", null, null, null, contacts, employees,
                version);
    }
}
