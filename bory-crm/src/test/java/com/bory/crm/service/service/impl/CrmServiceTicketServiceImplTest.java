package com.bory.crm.service.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
import com.bory.crm.service.domain.CrmServiceAssignment;
import com.bory.crm.service.domain.CrmServiceFeedback;
import com.bory.crm.service.domain.CrmServiceProcess;
import com.bory.crm.service.domain.CrmServiceTicket;
import com.bory.crm.service.domain.CrmServiceTicketItem;
import com.bory.crm.service.dto.CrmServiceDtos;
import com.bory.crm.service.mapper.CrmServiceAssignmentMapper;
import com.bory.crm.service.mapper.CrmServiceFeedbackMapper;
import com.bory.crm.service.mapper.CrmServiceProcessMapper;
import com.bory.crm.service.mapper.CrmServiceTicketItemMapper;
import com.bory.crm.service.mapper.CrmServiceTicketMapper;

class CrmServiceTicketServiceImplTest
{
    private CrmServiceTicketMapper ticketMapper;
    private CrmServiceTicketItemMapper ticketItemMapper;
    private CrmServiceAssignmentMapper assignmentMapper;
    private CrmServiceProcessMapper processMapper;
    private CrmServiceFeedbackMapper feedbackMapper;
    private CrmCustomerMapper customerMapper;
    private CrmCustomerContactMapper customerContactMapper;
    private CrmCompanyContext companyContext;
    private CrmDataScopeSupport dataScopeSupport;
    private CrmEmployeeValidator employeeValidator;
    private CrmNumberService numberService;
    private CrmServiceTicketServiceImpl service;

    @BeforeEach
    void setUp()
    {
        ticketMapper = mock(CrmServiceTicketMapper.class);
        ticketItemMapper = mock(CrmServiceTicketItemMapper.class);
        assignmentMapper = mock(CrmServiceAssignmentMapper.class);
        processMapper = mock(CrmServiceProcessMapper.class);
        feedbackMapper = mock(CrmServiceFeedbackMapper.class);
        customerMapper = mock(CrmCustomerMapper.class);
        customerContactMapper = mock(CrmCustomerContactMapper.class);
        companyContext = mock(CrmCompanyContext.class);
        dataScopeSupport = mock(CrmDataScopeSupport.class);
        employeeValidator = mock(CrmEmployeeValidator.class);
        numberService = mock(CrmNumberService.class);
        when(companyContext.currentCompanyId()).thenReturn(1L);
        when(numberService.next(eq("CRM_SERVICE_TICKET"), anyLong())).thenReturn("CRM-ST-202612-000001");
        when(ticketMapper.updateById(any(CrmServiceTicket.class))).thenReturn(1);
        when(ticketItemMapper.insert(any(CrmServiceTicketItem.class))).thenReturn(1);
        when(assignmentMapper.insert(any(CrmServiceAssignment.class))).thenReturn(1);
        when(processMapper.insert(any(CrmServiceProcess.class))).thenReturn(1);
        when(feedbackMapper.insert(any(CrmServiceFeedback.class))).thenReturn(1);
        service = new CrmServiceTicketServiceImpl(ticketMapper, ticketItemMapper, assignmentMapper, processMapper,
                feedbackMapper, customerMapper, customerContactMapper, companyContext, dataScopeSupport,
                employeeValidator, numberService);
    }

    @Test
    void pageTicketsInjectsDataScopeAndFillsCustomerNames()
    {
        CrmServiceDtos.Query query = new CrmServiceDtos.Query();
        Page<CrmServiceTicket> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(ticket(1L, "PENDING")));
        when(ticketMapper.selectTicketPage(any(), eq(query), eq(1L))).thenReturn(result);
        when(customerMapper.selectBatchIds(any())).thenReturn(List.of(customer(10L)));

        var page = service.pageTickets(new Page<>(1, 10), query);

        verify(dataScopeSupport).applyListScope(query, "t", "crm:service:list");
        assertEquals(1L, page.getTotal());
        assertEquals(1, page.getRecords().size());
        assertEquals("客户10", page.getRecords().get(0).customerName());
        assertEquals("CRM-ST-202612-000001", page.getRecords().get(0).ticketNo());
        assertEquals("PENDING", page.getRecords().get(0).ticketStatus());
    }

    @Test
    void getTicketEnforcesCompanyIsolationAndMissingRecord()
    {
        CrmServiceTicket foreign = ticket(2L, "PENDING");
        foreign.setCompanyId(2L);
        when(ticketMapper.selectById(2L)).thenReturn(foreign);

        assertEquals("服务单不存在",
                assertThrows(ServiceException.class, () -> service.getTicket(2L)).getMessage());
        assertEquals("服务单不存在",
                assertThrows(ServiceException.class, () -> service.getTicket(3L)).getMessage());
        verify(dataScopeSupport, never()).assertAccessible(any(), any(), any(), any());
        verify(ticketItemMapper, never()).selectList(any());
    }

    @Test
    void getTicketPropagatesDataScopeForbidden()
    {
        CrmServiceTicket ticket = ticket(1L, "PENDING");
        when(ticketMapper.selectById(1L)).thenReturn(ticket);
        doThrow(new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN)).when(dataScopeSupport)
                .assertAccessible(1L, 100L, 500L, "crm:service:list");

        ServiceException e = assertThrows(ServiceException.class, () -> service.getTicket(1L));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
        verify(ticketItemMapper, never()).selectList(any());
    }

    @Test
    void getTicketReturnsDetailCollectionsForAccessibleTicket()
    {
        CrmServiceTicket ticket = ticket(1L, "PROCESSING");
        when(ticketMapper.selectById(1L)).thenReturn(ticket);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        CrmServiceTicketItem item = new CrmServiceTicketItem();
        item.setId(11L);
        item.setCompanyId(1L);
        item.setTicketId(1L);
        item.setLineNo(1);
        item.setProblemDescription("表面划伤");
        when(ticketItemMapper.selectList(any())).thenReturn(List.of(item));

        CrmServiceAssignment assignment = new CrmServiceAssignment();
        assignment.setId(21L);
        assignment.setCompanyId(1L);
        assignment.setTicketId(1L);
        assignment.setAssignmentNo(1);
        assignment.setToEmployeeId(500L);
        when(assignmentMapper.selectList(any())).thenReturn(List.of(assignment));

        CrmServiceProcess process = new CrmServiceProcess();
        process.setId(31L);
        process.setCompanyId(1L);
        process.setTicketId(1L);
        process.setProcessNo(1);
        process.setProcessContent("处理内容");
        when(processMapper.selectList(any())).thenReturn(List.of(process));

        CrmServiceFeedback feedback = new CrmServiceFeedback();
        feedback.setId(41L);
        feedback.setCompanyId(1L);
        feedback.setTicketId(1L);
        feedback.setFeedbackNo(1);
        feedback.setFeedbackContent("反馈内容");
        when(feedbackMapper.selectList(any())).thenReturn(List.of(feedback));

        var detail = service.getTicket(1L);

        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        assertEquals("客户10", detail.ticket().customerName());
        assertEquals(1, detail.items().size());
        assertEquals("表面划伤", detail.items().get(0).problemDescription());
        assertEquals(1, detail.assignments().size());
        assertEquals(500L, detail.assignments().get(0).toEmployeeId());
        assertEquals(1, detail.processes().size());
        assertEquals("处理内容", detail.processes().get(0).processContent());
        assertEquals(1, detail.feedbacks().size());
        assertEquals("反馈内容", detail.feedbacks().get(0).feedbackContent());
    }

    @Test
    void createTicketAppliesDefaultsNumberAuditAndItems()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        AtomicReference<CrmServiceTicket> insertedTicket = new AtomicReference<>();
        when(ticketMapper.insert(any(CrmServiceTicket.class))).thenAnswer(inv -> {
            insertedTicket.set(inv.getArgument(0));
            return 1;
        });
        List<CrmServiceTicketItem> insertedItems = new ArrayList<>();
        when(ticketItemMapper.insert(any(CrmServiceTicketItem.class))).thenAnswer(inv -> {
            insertedItems.add(inv.getArgument(0));
            return 1;
        });

        var detail = service.createTicket(saveRequest(10L, 70L, " QUALITY ", null, 500L, null, items(), null), 99L);

        CrmServiceTicket saved = insertedTicket.get();
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCustomerId());
        assertEquals(70L, saved.getContactId());
        assertEquals("CRM-ST-202612-000001", saved.getTicketNo());
        assertEquals("QUALITY", saved.getTicketType());
        assertEquals("质量", saved.getProblemCategory());
        assertEquals("问题标题", saved.getTicketTitle());
        assertEquals("问题描述", saved.getProblemDescription());
        assertEquals("客户要求", saved.getCustomerRequirement());
        assertEquals("NORMAL", saved.getProblemPriority());
        assertEquals("B01", saved.getBatchCode());
        assertEquals("备注", saved.getRemarks());
        assertEquals("PENDING", saved.getTicketStatus());
        assertEquals(0, saved.getCustomerConfirmed());
        assertEquals(0, saved.getIsQualityIssue());
        assertNotNull(saved.getReceivedAt());
        assertEquals(1, saved.getVersion());
        assertEquals(99L, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
        assertEquals(99L, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
        assertEquals("0", saved.getDelFlag());
        verify(numberService).next("CRM_SERVICE_TICKET", saved.getId());
        verify(employeeValidator).requireActiveEmployee(500L, "服务单负责人");

        assertEquals(1, insertedItems.size());
        CrmServiceTicketItem item = insertedItems.get(0);
        assertNotNull(item.getId());
        assertEquals(1L, item.getCompanyId());
        assertEquals(saved.getId(), item.getTicketId());
        assertEquals(1, item.getLineNo());
        assertEquals("外观", item.getProblemCategory());
        assertEquals("P001", item.getProductCode());
        assertEquals("产品A", item.getProductName());
        assertEquals("规格A", item.getSpecification());
        assertEquals("B01", item.getBatchCode());
        assertEquals(0, new BigDecimal("2.5").compareTo(item.getAffectedQuantity()));
        assertEquals("件", item.getAffectedUnit());
        assertEquals("表面划伤", item.getProblemDescription());
        assertEquals("换货", item.getCustomerRequirement());
        assertEquals(99L, item.getCreateBy());
        assertEquals(99L, item.getUpdateBy());
        assertNotNull(item.getCreateTime());
        assertEquals("0", item.getDelFlag());

        assertEquals("CRM-ST-202612-000001", detail.ticket().ticketNo());
        assertEquals("PENDING", detail.ticket().ticketStatus());
        assertEquals("客户10", detail.ticket().customerName());
        assertEquals(1, detail.items().size());
        assertEquals("表面划伤", detail.items().get(0).problemDescription());
        assertTrue(detail.assignments().isEmpty());
        assertTrue(detail.processes().isEmpty());
        assertTrue(detail.feedbacks().isEmpty());
    }

    @Test
    void createTicketRejectsCrossCompanyCustomerAndForeignContact()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L, 2L));
        assertEquals("客户不存在", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, 500L, null, items(), null),
                        99L)).getMessage());

        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 11L, 1L));
        assertEquals("联系人不存在或不属于该客户", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, 70L, "QUALITY", null, 500L, null, items(), null),
                        99L)).getMessage());

        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 2L));
        assertEquals("联系人不存在或不属于该客户", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, 70L, "QUALITY", null, 500L, null, items(), null),
                        99L)).getMessage());

        when(customerContactMapper.selectById(70L)).thenReturn(null);
        assertEquals("联系人不存在或不属于该客户", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, 70L, "QUALITY", null, 500L, null, items(), null),
                        99L)).getMessage());

        verify(ticketMapper, never()).insert(any(CrmServiceTicket.class));
        verify(numberService, never()).next(any(), anyLong());
        verify(employeeValidator, never()).requireActiveEmployee(any(), any());
    }

    @Test
    void createTicketValidatesEmployeeFieldsAndItems()
    {
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        assertEquals("服务类型不合法", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "FLY", null, 500L, null, items(), null), 99L))
                .getMessage());
        assertEquals("问题标题不能为空", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequestWithTitle("  "), 99L)).getMessage());
        assertEquals("优先级不合法", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", "SUPER", 500L, null, items(), null),
                        99L)).getMessage());
        assertEquals("服务单负责人不能为空", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, null, null, items(), null),
                        99L)).getMessage());

        doThrow(new ServiceException("员工不存在或已停用")).when(employeeValidator)
                .requireActiveEmployee(999L, "服务单负责人");
        assertEquals("员工不存在或已停用", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, 999L, null, items(), null),
                        99L)).getMessage());

        assertEquals("质量问题标识仅支持0或1", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, 500L, 2, items(), null), 99L))
                .getMessage());
        assertEquals("问题明细不能为空", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, 500L, null, List.of(), null),
                        99L)).getMessage());
        assertEquals("问题明细不能为空", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, 500L, null, null, null), 99L))
                .getMessage());
        assertEquals("问题描述不能为空", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, 500L, null,
                        List.of(item("  ", BigDecimal.ONE)), null), 99L)).getMessage());
        assertEquals("影响数量不能为负数", assertThrows(ServiceException.class,
                () -> service.createTicket(saveRequest(10L, null, "QUALITY", null, 500L, null,
                        List.of(item("问题", BigDecimal.ONE.negate())), null), 99L)).getMessage());

        verify(ticketMapper, never()).insert(any(CrmServiceTicket.class));
        verify(ticketItemMapper, never()).insert(any(CrmServiceTicketItem.class));
        verify(numberService, never()).next(any(), anyLong());
    }

    @Test
    void updateTicketRejectsNonPendingAndOptimisticConflicts()
    {
        CrmServiceTicket accepted = ticket(1L, "ACCEPTED");
        when(ticketMapper.selectById(1L)).thenReturn(accepted);
        assertEquals("当前服务单状态不允许修改", assertThrows(ServiceException.class,
                () -> service.updateTicket(1L, saveRequest(10L, null, "QUALITY", null, 500L, null, items(), 1),
                        99L)).getMessage());

        CrmServiceTicket pending = ticket(2L, "PENDING");
        pending.setVersion(2);
        when(ticketMapper.selectById(2L)).thenReturn(pending);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.updateTicket(2L, saveRequest(10L, null, "QUALITY", null, 500L, null, items(), null),
                        99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());
        assertEquals("请求缺少服务单的版本号，请刷新页面后重试", missing.getMessage());

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.updateTicket(2L, saveRequest(10L, null, "QUALITY", null, 500L, null, items(), 1), 99L));
        assertEquals(HttpStatus.CONFLICT, stale.getCode());
        assertEquals("服务单已被他人修改或删除，请刷新后重试", stale.getMessage());

        assertEquals("不能修改服务单所属客户", assertThrows(ServiceException.class,
                () -> service.updateTicket(2L, saveRequest(11L, null, "QUALITY", null, 500L, null, items(), 2),
                        99L)).getMessage());
        verify(ticketMapper, never()).updateById(any(CrmServiceTicket.class));
        verify(ticketItemMapper, never()).deleteByTicket(anyLong(), anyLong());
        verify(ticketItemMapper, never()).insert(any(CrmServiceTicketItem.class));

        when(ticketMapper.updateById(any(CrmServiceTicket.class))).thenReturn(0);
        ServiceException zeroRows = assertThrows(ServiceException.class,
                () -> service.updateTicket(2L, saveRequest(10L, null, "QUALITY", null, 500L, null, items(), 2), 99L));
        assertEquals(HttpStatus.CONFLICT, zeroRows.getCode());
        verify(ticketMapper, times(1)).updateById(any(CrmServiceTicket.class));
        verify(ticketItemMapper, never()).deleteByTicket(anyLong(), anyLong());
    }

    @Test
    void updateTicketReplacesItemsAndPersistsEditableFields()
    {
        CrmServiceTicket existing = ticket(2L, "PENDING");
        existing.setVersion(2);
        existing.setProblemPriority("LOW");
        LocalDateTime originalReceivedAt = LocalDateTime.of(2026, 12, 20, 8, 0);
        existing.setReceivedAt(originalReceivedAt);
        when(ticketMapper.selectById(2L)).thenReturn(existing);
        when(customerMapper.selectById(10L)).thenReturn(customer(10L));
        List<CrmServiceTicketItem> insertedItems = new ArrayList<>();
        when(ticketItemMapper.insert(any(CrmServiceTicketItem.class))).thenAnswer(inv -> {
            insertedItems.add(inv.getArgument(0));
            return 1;
        });
        CrmServiceAssignment historyAssignment = new CrmServiceAssignment();
        historyAssignment.setId(21L);
        historyAssignment.setCompanyId(1L);
        historyAssignment.setTicketId(2L);
        historyAssignment.setAssignmentNo(1);
        historyAssignment.setToEmployeeId(500L);
        when(assignmentMapper.selectList(any())).thenReturn(List.of(historyAssignment));

        List<CrmServiceDtos.ItemInput> newItems = List.of(new CrmServiceDtos.ItemInput(" 新分类 ", 300L, " P002 ",
                " 产品B ", " 规格B ", " B02 ", new BigDecimal("3"), " 台 ", " 新问题描述 ", " 新要求 "));
        var detail = service.updateTicket(2L,
                saveRequest(10L, null, " COMPLAINT ", " HIGH ", 501L, 1, newItems, 2), 99L);

        assertEquals("COMPLAINT", existing.getTicketType());
        assertEquals("问题标题", existing.getTicketTitle());
        assertEquals("HIGH", existing.getProblemPriority());
        assertEquals(501L, existing.getResponsibleEmployeeId());
        assertEquals(1, existing.getIsQualityIssue());
        assertEquals("B01", existing.getBatchCode());
        assertEquals("备注", existing.getRemarks());
        assertEquals("PENDING", existing.getTicketStatus());
        assertEquals(10L, existing.getCustomerId());
        assertEquals("CRM-ST-202612-000001", existing.getTicketNo());
        assertEquals(originalReceivedAt, existing.getReceivedAt());
        assertEquals(99L, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        verify(ticketMapper).updateById(existing);
        verify(ticketItemMapper).deleteByTicket(2L, 1L);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        verify(employeeValidator).requireActiveEmployee(501L, "服务单负责人");

        assertEquals(1, insertedItems.size());
        CrmServiceTicketItem item = insertedItems.get(0);
        assertEquals(2L, item.getTicketId());
        assertEquals(1L, item.getCompanyId());
        assertEquals(1, item.getLineNo());
        assertEquals("新分类", item.getProblemCategory());
        assertEquals("P002", item.getProductCode());
        assertEquals("新问题描述", item.getProblemDescription());
        assertEquals(99L, item.getCreateBy());
        assertEquals("0", item.getDelFlag());

        assertEquals(1, detail.items().size());
        assertEquals("新问题描述", detail.items().get(0).problemDescription());
        assertEquals(1, detail.assignments().size());
        assertEquals(500L, detail.assignments().get(0).toEmployeeId());
        assertTrue(detail.processes().isEmpty());
        assertTrue(detail.feedbacks().isEmpty());
    }

    @Test
    void acceptTicketTransitionsPendingAndWritesProcessRecord()
    {
        CrmServiceTicket ticket = ticket(1L, "PENDING");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        when(processMapper.selectMaxProcessNo(1L, 1L)).thenReturn(2);
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);

        var detail = service.acceptTicket(1L, new CrmServiceDtos.AcceptRequest(501L, 200L, " 同意受理 "), 99L);

        assertEquals("ACCEPTED", ticket.getTicketStatus());
        assertEquals(501L, ticket.getResponsibleEmployeeId());
        assertEquals(200L, ticket.getDeptId());
        assertNotNull(ticket.getReceivedAt());
        assertEquals(99L, ticket.getUpdateBy());
        assertNotNull(ticket.getUpdateTime());
        verify(ticketMapper).selectForUpdate(1L, 1L);
        verify(ticketMapper).updateById(ticket);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        verify(employeeValidator).requireActiveEmployee(501L, "服务单负责人");
        verify(processMapper).insert(processCaptor.capture());
        CrmServiceProcess record = processCaptor.getValue();
        assertNotNull(record.getId());
        assertEquals(1L, record.getCompanyId());
        assertEquals(1L, record.getTicketId());
        assertEquals(3, record.getProcessNo());
        assertEquals("OTHER", record.getProcessType());
        assertEquals("服务单受理", record.getProcessTitle());
        assertEquals("同意受理", record.getProcessContent());
        assertEquals(501L, record.getProcessEmployeeId());
        assertNotNull(record.getProcessAt());
        assertEquals(99L, record.getCreateBy());
        assertEquals(99L, record.getUpdateBy());
        assertNotNull(record.getCreateTime());
        assertEquals("0", record.getDelFlag());
        assertEquals("ACCEPTED", detail.ticket().ticketStatus());
    }

    @Test
    void acceptTicketUsesDefaultsAndRejectsIllegalTransitions()
    {
        CrmServiceTicket pending = ticket(1L, "PENDING");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(pending);
        service.acceptTicket(1L, null, 99L);
        assertEquals("ACCEPTED", pending.getTicketStatus());
        assertEquals(500L, pending.getResponsibleEmployeeId());
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);
        verify(processMapper).insert(processCaptor.capture());
        assertEquals("服务单已受理", processCaptor.getValue().getProcessContent());
        assertEquals(500L, processCaptor.getValue().getProcessEmployeeId());

        CrmServiceTicket accepted = ticket(2L, "ACCEPTED");
        when(ticketMapper.selectForUpdate(2L, 1L)).thenReturn(accepted);
        assertEquals("当前服务单状态不允许受理", assertThrows(ServiceException.class,
                () -> service.acceptTicket(2L, null, 99L)).getMessage());
        verify(ticketMapper, never()).updateById(accepted);

        CrmServiceTicket noOwner = ticket(3L, "PENDING");
        noOwner.setResponsibleEmployeeId(null);
        when(ticketMapper.selectForUpdate(3L, 1L)).thenReturn(noOwner);
        assertEquals("服务单负责人不能为空", assertThrows(ServiceException.class,
                () -> service.acceptTicket(3L, null, 99L)).getMessage());
        verify(ticketMapper, never()).updateById(noOwner);

        CrmServiceTicket invalidOwner = ticket(4L, "PENDING");
        when(ticketMapper.selectForUpdate(4L, 1L)).thenReturn(invalidOwner);
        doThrow(new ServiceException("员工不存在或已停用")).when(employeeValidator)
                .requireActiveEmployee(999L, "服务单负责人");
        assertEquals("员工不存在或已停用", assertThrows(ServiceException.class,
                () -> service.acceptTicket(4L, new CrmServiceDtos.AcceptRequest(999L, null, null), 99L))
                .getMessage());
        verify(ticketMapper, never()).updateById(invalidOwner);
        verify(processMapper, times(1)).insert(any(CrmServiceProcess.class));
    }

    @Test
    void acceptTicketRejectsMissingTicketAndForbiddenDataScope()
    {
        assertEquals("服务单不存在", assertThrows(ServiceException.class,
                () -> service.acceptTicket(5L, null, 99L)).getMessage());

        CrmServiceTicket guarded = ticket(6L, "PENDING");
        when(ticketMapper.selectForUpdate(6L, 1L)).thenReturn(guarded);
        doThrow(new ServiceException("无权访问该数据", HttpStatus.FORBIDDEN)).when(dataScopeSupport)
                .assertAccessible(1L, 100L, 500L, "crm:service:list");
        ServiceException e = assertThrows(ServiceException.class, () -> service.acceptTicket(6L, null, 99L));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
        verify(ticketMapper, never()).updateById(guarded);
        verify(processMapper, never()).insert(any(CrmServiceProcess.class));
    }

    @Test
    void assignTicketRecordsAssignmentAndProcessWithOperatorTimes()
    {
        CrmServiceTicket ticket = ticket(1L, "ACCEPTED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        when(assignmentMapper.selectMaxAssignmentNo(1L, 1L)).thenReturn(1);
        when(processMapper.selectMaxProcessNo(1L, 1L)).thenReturn(4);
        ArgumentCaptor<CrmServiceAssignment> assignmentCaptor = ArgumentCaptor.forClass(CrmServiceAssignment.class);
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);

        var detail = service.assignTicket(1L, new CrmServiceDtos.AssignRequest(502L, 200L, " 转交售后 "), 99L);

        assertEquals("ASSIGNED", ticket.getTicketStatus());
        assertEquals(502L, ticket.getResponsibleEmployeeId());
        assertEquals(200L, ticket.getDeptId());
        assertEquals(99L, ticket.getUpdateBy());
        assertNotNull(ticket.getUpdateTime());
        verify(ticketMapper).selectForUpdate(1L, 1L);
        verify(ticketMapper).updateById(ticket);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        verify(employeeValidator).requireActiveEmployee(502L, "被分派员工");

        verify(assignmentMapper).insert(assignmentCaptor.capture());
        CrmServiceAssignment assignment = assignmentCaptor.getValue();
        assertNotNull(assignment.getId());
        assertEquals(1L, assignment.getCompanyId());
        assertEquals(1L, assignment.getTicketId());
        assertEquals(2, assignment.getAssignmentNo());
        assertEquals(500L, assignment.getFromEmployeeId());
        assertEquals(502L, assignment.getToEmployeeId());
        assertEquals(100L, assignment.getFromDeptId());
        assertEquals(200L, assignment.getToDeptId());
        assertEquals("转交售后", assignment.getAssignmentReason());
        assertEquals(99L, assignment.getAssignedBy());
        assertNotNull(assignment.getAssignedAt());
        assertEquals(99L, assignment.getCreateBy());
        assertNotNull(assignment.getCreateTime());
        assertEquals(99L, assignment.getUpdateBy());
        assertEquals("0", assignment.getDelFlag());

        verify(processMapper).insert(processCaptor.capture());
        CrmServiceProcess record = processCaptor.getValue();
        assertEquals(5, record.getProcessNo());
        assertEquals("OTHER", record.getProcessType());
        assertEquals("服务单分派", record.getProcessTitle());
        assertEquals("转交售后", record.getProcessContent());
        assertEquals(502L, record.getProcessEmployeeId());
        assertNotNull(record.getProcessAt());
        assertEquals(99L, record.getCreateBy());
        assertEquals("0", record.getDelFlag());
        assertEquals("ASSIGNED", detail.ticket().ticketStatus());
    }

    @Test
    void assignTicketAllowsProcessingStatesAndRejectsIllegalOnes()
    {
        String[] allowed = { "ACCEPTED", "ASSIGNED", "PROCESSING", "WAITING_CUSTOMER", "WAITING_INTERNAL" };
        long id = 10L;
        for (String status : allowed)
        {
            long ticketId = id++;
            CrmServiceTicket ticket = ticket(ticketId, status);
            when(ticketMapper.selectForUpdate(ticketId, 1L)).thenReturn(ticket);
            service.assignTicket(ticketId, new CrmServiceDtos.AssignRequest(502L, null, null), 99L);
            assertEquals("ASSIGNED", ticket.getTicketStatus());
            assertEquals(100L, ticket.getDeptId());
            assertEquals(502L, ticket.getResponsibleEmployeeId());
        }
        verify(assignmentMapper, times(allowed.length)).insert(any(CrmServiceAssignment.class));
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);
        verify(processMapper, times(allowed.length)).insert(processCaptor.capture());
        assertEquals("服务单已分派给员工502", processCaptor.getAllValues().get(0).getProcessContent());

        String[] denied = { "PENDING", "RESOLVED", "CLOSED", "CANCELLED" };
        for (String status : denied)
        {
            long ticketId = id++;
            CrmServiceTicket ticket = ticket(ticketId, status);
            when(ticketMapper.selectForUpdate(ticketId, 1L)).thenReturn(ticket);
            assertEquals("当前服务单状态不允许分派", assertThrows(ServiceException.class,
                    () -> service.assignTicket(ticketId, new CrmServiceDtos.AssignRequest(502L, null, null), 99L))
                    .getMessage());
            verify(ticketMapper, never()).updateById(ticket);
        }
        verify(assignmentMapper, times(allowed.length)).insert(any(CrmServiceAssignment.class));
    }

    @Test
    void assignTicketRejectsMissingOrInvalidEmployeeAndNullRequest()
    {
        assertEquals("分派参数不能为空",
                assertThrows(ServiceException.class, () -> service.assignTicket(1L, null, 99L)).getMessage());

        CrmServiceTicket ticket = ticket(1L, "ACCEPTED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        assertEquals("被分派员工不能为空", assertThrows(ServiceException.class,
                () -> service.assignTicket(1L, new CrmServiceDtos.AssignRequest(null, 200L, null), 99L))
                .getMessage());

        doThrow(new ServiceException("员工不存在或已停用")).when(employeeValidator)
                .requireActiveEmployee(999L, "被分派员工");
        assertEquals("员工不存在或已停用", assertThrows(ServiceException.class,
                () -> service.assignTicket(1L, new CrmServiceDtos.AssignRequest(999L, 200L, null), 99L))
                .getMessage());
        verify(ticketMapper, never()).updateById(any(CrmServiceTicket.class));
        verify(assignmentMapper, never()).insert(any(CrmServiceAssignment.class));
        verify(processMapper, never()).insert(any(CrmServiceProcess.class));
    }

    @Test
    void processTicketTransitionsAndWritesRecord()
    {
        CrmServiceTicket ticket = ticket(1L, "ASSIGNED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        LocalDateTime followup = LocalDateTime.of(2026, 12, 25, 10, 0);
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);

        var detail = service.addProcess(1L, new CrmServiceDtos.ProcessRequest(" INVESTIGATION ", " 现场调查 ",
                " 已联系客户 ", " 确认受潮 ", " 同意更换 ", 1, followup, 503L), 99L);

        assertEquals("PROCESSING", ticket.getTicketStatus());
        assertEquals(99L, ticket.getUpdateBy());
        assertNotNull(ticket.getUpdateTime());
        verify(ticketMapper).selectForUpdate(1L, 1L);
        verify(ticketMapper).updateById(ticket);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        verify(employeeValidator).requireActiveEmployee(503L, "处理人员");
        verify(processMapper).insert(processCaptor.capture());
        CrmServiceProcess record = processCaptor.getValue();
        assertEquals(1, record.getProcessNo());
        assertEquals("INVESTIGATION", record.getProcessType());
        assertEquals("现场调查", record.getProcessTitle());
        assertEquals("已联系客户", record.getProcessContent());
        assertEquals("确认受潮", record.getInvestigationResult());
        assertEquals("同意更换", record.getSolutionContent());
        assertEquals(1, record.getIsCustomerVisible());
        assertEquals(503L, record.getProcessEmployeeId());
        assertEquals(followup, record.getNextFollowupAt());
        assertNotNull(record.getProcessAt());
        assertEquals(99L, record.getCreateBy());
        assertEquals(99L, record.getUpdateBy());
        assertEquals("0", record.getDelFlag());
        assertEquals("PROCESSING", detail.ticket().ticketStatus());

        CrmServiceTicket second = ticket(2L, "ACCEPTED");
        when(ticketMapper.selectForUpdate(2L, 1L)).thenReturn(second);
        service.addProcess(2L, new CrmServiceDtos.ProcessRequest(null, null, " 沟通记录 ", null, null, null, null,
                null), 99L);
        ArgumentCaptor<CrmServiceProcess> secondCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);
        verify(processMapper, times(2)).insert(secondCaptor.capture());
        CrmServiceProcess defaultRecord = secondCaptor.getAllValues().get(1);
        assertEquals(1, defaultRecord.getProcessNo());
        assertEquals("OTHER", defaultRecord.getProcessType());
        assertEquals("沟通记录", defaultRecord.getProcessContent());
        assertEquals(0, defaultRecord.getIsCustomerVisible());
        assertEquals(500L, defaultRecord.getProcessEmployeeId());
        assertNull(defaultRecord.getNextFollowupAt());
    }

    @Test
    void processTicketRejectsIllegalStatesAndInvalidInput()
    {
        CrmServiceTicket ticket = ticket(1L, "ASSIGNED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);

        assertEquals("处理内容不能为空", assertThrows(ServiceException.class,
                () -> service.addProcess(1L, new CrmServiceDtos.ProcessRequest(null, null, "  ", null, null, null,
                        null, null), 99L)).getMessage());
        assertEquals("处理类型不合法", assertThrows(ServiceException.class,
                () -> service.addProcess(1L, new CrmServiceDtos.ProcessRequest("FLY", null, "内容", null, null, null,
                        null, null), 99L)).getMessage());
        assertEquals("客户可见标识仅支持0或1", assertThrows(ServiceException.class,
                () -> service.addProcess(1L, new CrmServiceDtos.ProcessRequest(null, null, "内容", null, null, 2,
                        null, null), 99L)).getMessage());

        doThrow(new ServiceException("员工不存在或已停用")).when(employeeValidator)
                .requireActiveEmployee(999L, "处理人员");
        assertEquals("员工不存在或已停用", assertThrows(ServiceException.class,
                () -> service.addProcess(1L, new CrmServiceDtos.ProcessRequest(null, null, "内容", null, null, null,
                        null, 999L), 99L)).getMessage());
        verify(ticketMapper, never()).updateById(any(CrmServiceTicket.class));

        String[] denied = { "PENDING", "RESOLVED", "CLOSED", "CANCELLED" };
        long id = 10L;
        for (String status : denied)
        {
            long ticketId = id++;
            CrmServiceTicket deniedTicket = ticket(ticketId, status);
            when(ticketMapper.selectForUpdate(ticketId, 1L)).thenReturn(deniedTicket);
            assertEquals("当前服务单状态不允许新增处理记录", assertThrows(ServiceException.class,
                    () -> service.addProcess(ticketId, new CrmServiceDtos.ProcessRequest(null, null, "内容", null,
                            null, null, null, null), 99L)).getMessage());
            verify(ticketMapper, never()).updateById(deniedTicket);
        }
        verify(processMapper, never()).insert(any(CrmServiceProcess.class));
    }

    @Test
    void resolveTicketTransitionsAndWritesRecord()
    {
        CrmServiceTicket ticket = ticket(1L, "PROCESSING");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        when(processMapper.selectMaxProcessNo(1L, 1L)).thenReturn(1);
        LocalDateTime followup = LocalDateTime.of(2026, 12, 26, 9, 0);
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);

        var detail = service.resolveTicket(1L,
                new CrmServiceDtos.ResolveRequest(" 已更换新机 ", " 确认损坏 ", 1, followup), 99L);

        assertEquals("RESOLVED", ticket.getTicketStatus());
        assertEquals(99L, ticket.getUpdateBy());
        assertNotNull(ticket.getUpdateTime());
        verify(ticketMapper).updateById(ticket);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        verify(processMapper).insert(processCaptor.capture());
        CrmServiceProcess record = processCaptor.getValue();
        assertEquals(2, record.getProcessNo());
        assertEquals("SOLUTION", record.getProcessType());
        assertEquals("提交处理结果", record.getProcessTitle());
        assertEquals("已更换新机", record.getProcessContent());
        assertEquals("确认损坏", record.getInvestigationResult());
        assertEquals("已更换新机", record.getSolutionContent());
        assertEquals(1, record.getIsCustomerVisible());
        assertEquals(500L, record.getProcessEmployeeId());
        assertEquals(followup, record.getNextFollowupAt());
        assertNotNull(record.getProcessAt());
        assertEquals(99L, record.getCreateBy());
        assertEquals(99L, record.getUpdateBy());
        assertEquals("0", record.getDelFlag());
        assertEquals("RESOLVED", detail.ticket().ticketStatus());
    }

    @Test
    void resolveTicketRejectsBlankContentAndIllegalStates()
    {
        assertEquals("解决参数不能为空",
                assertThrows(ServiceException.class, () -> service.resolveTicket(1L, null, 99L)).getMessage());

        CrmServiceTicket ticket = ticket(1L, "PROCESSING");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        assertEquals("解决说明不能为空", assertThrows(ServiceException.class,
                () -> service.resolveTicket(1L, new CrmServiceDtos.ResolveRequest("  ", null, 0, null), 99L))
                .getMessage());
        verify(ticketMapper, never()).updateById(any(CrmServiceTicket.class));

        String[] denied = { "PENDING", "RESOLVED", "CLOSED", "CANCELLED" };
        long id = 10L;
        for (String status : denied)
        {
            long ticketId = id++;
            CrmServiceTicket deniedTicket = ticket(ticketId, status);
            when(ticketMapper.selectForUpdate(ticketId, 1L)).thenReturn(deniedTicket);
            assertEquals("当前服务单状态不允许提交处理结果", assertThrows(ServiceException.class,
                    () -> service.resolveTicket(ticketId,
                            new CrmServiceDtos.ResolveRequest("解决说明", null, 0, null), 99L)).getMessage());
            verify(ticketMapper, never()).updateById(deniedTicket);
        }
        verify(processMapper, never()).insert(any(CrmServiceProcess.class));
    }

    @Test
    void closeTicketTransitionsRequiresReasonAndWritesRecord()
    {
        CrmServiceTicket ticket = ticket(1L, "RESOLVED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);

        var detail = service.closeTicket(1L, new CrmServiceDtos.CloseRequest(" 客户确认完成 "), 99L);

        assertEquals("CLOSED", ticket.getTicketStatus());
        assertNotNull(ticket.getClosedAt());
        assertEquals(99L, ticket.getClosedBy());
        assertEquals("客户确认完成", ticket.getCloseReason());
        assertEquals(99L, ticket.getUpdateBy());
        assertNotNull(ticket.getUpdateTime());
        verify(ticketMapper).updateById(ticket);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        verify(processMapper).insert(processCaptor.capture());
        CrmServiceProcess record = processCaptor.getValue();
        assertEquals(1, record.getProcessNo());
        assertEquals("OTHER", record.getProcessType());
        assertEquals("关闭服务单", record.getProcessTitle());
        assertEquals("客户确认完成", record.getProcessContent());
        assertEquals(500L, record.getProcessEmployeeId());
        assertNotNull(record.getProcessAt());
        assertEquals(99L, record.getCreateBy());
        assertEquals("0", record.getDelFlag());
        assertEquals("CLOSED", detail.ticket().ticketStatus());

        CrmServiceTicket waiting = ticket(2L, "WAITING_CUSTOMER");
        when(ticketMapper.selectForUpdate(2L, 1L)).thenReturn(waiting);
        service.closeTicket(2L, new CrmServiceDtos.CloseRequest("内部关闭"), 99L);
        assertEquals("CLOSED", waiting.getTicketStatus());
        verify(processMapper, times(2)).insert(any(CrmServiceProcess.class));

        CrmServiceTicket noReason = ticket(3L, "RESOLVED");
        when(ticketMapper.selectForUpdate(3L, 1L)).thenReturn(noReason);
        assertEquals("关闭原因不能为空", assertThrows(ServiceException.class,
                () -> service.closeTicket(3L, new CrmServiceDtos.CloseRequest(" "), 99L)).getMessage());
        verify(ticketMapper, never()).updateById(noReason);
    }

    @Test
    void closeTicketRejectsNullRequestAndIllegalStates()
    {
        assertEquals("关闭参数不能为空",
                assertThrows(ServiceException.class, () -> service.closeTicket(1L, null, 99L)).getMessage());

        String[] denied = { "PENDING", "ACCEPTED", "ASSIGNED", "PROCESSING", "CLOSED", "CANCELLED" };
        long id = 10L;
        for (String status : denied)
        {
            long ticketId = id++;
            CrmServiceTicket deniedTicket = ticket(ticketId, status);
            when(ticketMapper.selectForUpdate(ticketId, 1L)).thenReturn(deniedTicket);
            assertEquals("当前服务单状态不允许关闭", assertThrows(ServiceException.class,
                    () -> service.closeTicket(ticketId, new CrmServiceDtos.CloseRequest("关闭原因"), 99L))
                    .getMessage());
            verify(ticketMapper, never()).updateById(deniedTicket);
        }
        verify(processMapper, never()).insert(any(CrmServiceProcess.class));
    }

    @Test
    void reopenTicketClearsClosedFieldsAndWritesRecord()
    {
        CrmServiceTicket ticket = ticket(1L, "CLOSED");
        ticket.setClosedAt(LocalDateTime.of(2026, 12, 23, 17, 0));
        ticket.setClosedBy(99L);
        ticket.setCloseReason("客户确认完成");
        ticket.setCustomerConfirmed(1);
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        when(processMapper.selectMaxProcessNo(1L, 1L)).thenReturn(3);
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);

        var detail = service.reopenTicket(1L, new CrmServiceDtos.ReopenRequest(" 问题复发 "), 99L);

        assertEquals("PROCESSING", ticket.getTicketStatus());
        assertNull(ticket.getClosedAt());
        assertNull(ticket.getClosedBy());
        assertNull(ticket.getCloseReason());
        assertEquals(0, ticket.getCustomerConfirmed());
        assertEquals(99L, ticket.getUpdateBy());
        assertNotNull(ticket.getUpdateTime());
        verify(ticketMapper).updateById(ticket);
        verify(processMapper).insert(processCaptor.capture());
        CrmServiceProcess record = processCaptor.getValue();
        assertEquals(4, record.getProcessNo());
        assertEquals("OTHER", record.getProcessType());
        assertEquals("重新打开服务单", record.getProcessTitle());
        assertEquals("问题复发", record.getProcessContent());
        assertEquals(500L, record.getProcessEmployeeId());
        assertNotNull(record.getProcessAt());
        assertEquals(99L, record.getCreateBy());
        assertEquals("0", record.getDelFlag());
        assertEquals("PROCESSING", detail.ticket().ticketStatus());

        CrmServiceTicket resolved = ticket(2L, "RESOLVED");
        when(ticketMapper.selectForUpdate(2L, 1L)).thenReturn(resolved);
        service.reopenTicket(2L, new CrmServiceDtos.ReopenRequest("复核不通过"), 99L);
        assertEquals("PROCESSING", resolved.getTicketStatus());
        verify(processMapper, times(2)).insert(any(CrmServiceProcess.class));
    }

    @Test
    void reopenTicketRejectsBlankReasonAndIllegalStates()
    {
        assertEquals("重新打开参数不能为空",
                assertThrows(ServiceException.class, () -> service.reopenTicket(1L, null, 99L)).getMessage());

        CrmServiceTicket ticket = ticket(1L, "RESOLVED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        assertEquals("重新打开原因不能为空", assertThrows(ServiceException.class,
                () -> service.reopenTicket(1L, new CrmServiceDtos.ReopenRequest("  "), 99L)).getMessage());
        verify(ticketMapper, never()).updateById(any(CrmServiceTicket.class));

        String[] denied = { "PENDING", "ACCEPTED", "ASSIGNED", "PROCESSING", "CANCELLED" };
        long id = 10L;
        for (String status : denied)
        {
            long ticketId = id++;
            CrmServiceTicket deniedTicket = ticket(ticketId, status);
            when(ticketMapper.selectForUpdate(ticketId, 1L)).thenReturn(deniedTicket);
            assertEquals("当前服务单状态不允许重新打开", assertThrows(ServiceException.class,
                    () -> service.reopenTicket(ticketId, new CrmServiceDtos.ReopenRequest("原因"), 99L))
                    .getMessage());
            verify(ticketMapper, never()).updateById(deniedTicket);
        }
        verify(processMapper, never()).insert(any(CrmServiceProcess.class));
    }

    @Test
    void feedbackRecordsFeedbackWithIncrementedNumberAndProcess()
    {
        CrmServiceTicket ticket = ticket(1L, "RESOLVED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        when(customerContactMapper.selectById(70L)).thenReturn(contact(70L, 10L, 1L));
        when(feedbackMapper.selectMaxFeedbackNo(1L, 1L)).thenReturn(1);
        when(processMapper.selectMaxProcessNo(1L, 1L)).thenReturn(2);
        LocalDateTime feedbackAt = LocalDateTime.of(2026, 12, 24, 15, 0);
        LocalDateTime followupAt = LocalDateTime.of(2026, 12, 30, 9, 0);
        ArgumentCaptor<CrmServiceFeedback> feedbackCaptor = ArgumentCaptor.forClass(CrmServiceFeedback.class);
        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);

        var detail = service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(1, 9, " SATISFIED ", " 很满意 ", 70L,
                feedbackAt, 1, followupAt), 99L);

        assertEquals("RESOLVED", ticket.getTicketStatus());
        assertEquals(1, ticket.getCustomerConfirmed());
        assertEquals(feedbackAt, ticket.getCustomerFeedbackAt());
        assertEquals(99L, ticket.getUpdateBy());
        assertNotNull(ticket.getUpdateTime());
        verify(ticketMapper).selectForUpdate(1L, 1L);
        verify(ticketMapper).updateById(ticket);
        verify(dataScopeSupport).assertAccessible(1L, 100L, 500L, "crm:service:list");
        verify(customerContactMapper).selectById(70L);

        verify(feedbackMapper).insert(feedbackCaptor.capture());
        CrmServiceFeedback feedback = feedbackCaptor.getValue();
        assertNotNull(feedback.getId());
        assertEquals(1L, feedback.getCompanyId());
        assertEquals(1L, feedback.getTicketId());
        assertEquals(2, feedback.getFeedbackNo());
        assertEquals(1, feedback.getCustomerConfirmed());
        assertEquals(9, feedback.getSatisfactionScore());
        assertEquals("SATISFIED", feedback.getSatisfactionLevel());
        assertEquals("很满意", feedback.getFeedbackContent());
        assertEquals(70L, feedback.getFeedbackContactId());
        assertEquals(feedbackAt, feedback.getFeedbackAt());
        assertEquals(1, feedback.getNeedFollowup());
        assertEquals(followupAt, feedback.getFollowupAt());
        assertEquals(99L, feedback.getCreateBy());
        assertNotNull(feedback.getCreateTime());
        assertEquals(99L, feedback.getUpdateBy());
        assertEquals("0", feedback.getDelFlag());

        verify(processMapper).insert(processCaptor.capture());
        CrmServiceProcess record = processCaptor.getValue();
        assertEquals(3, record.getProcessNo());
        assertEquals("FOLLOWUP", record.getProcessType());
        assertEquals("客户反馈", record.getProcessTitle());
        assertTrue(record.getProcessContent().contains("客户已确认解决"));
        assertTrue(record.getProcessContent().contains("满意度等级：SATISFIED"));
        assertTrue(record.getProcessContent().contains("反馈内容：很满意"));
        assertTrue(record.getProcessContent().contains("需要再次跟进"));
        assertEquals(500L, record.getProcessEmployeeId());
        assertEquals(followupAt, record.getNextFollowupAt());
        assertNotNull(record.getProcessAt());
        assertEquals(99L, record.getCreateBy());
        assertEquals("0", record.getDelFlag());
        assertEquals("RESOLVED", detail.ticket().ticketStatus());
    }

    @Test
    void feedbackStatusTransitionsByConfirmResultAndClosedStaysClosed()
    {
        CrmServiceTicket resolved = ticket(2L, "RESOLVED");
        when(ticketMapper.selectForUpdate(2L, 1L)).thenReturn(resolved);
        var resolvedDetail = service.addFeedback(2L, new CrmServiceDtos.FeedbackRequest(0, null, null, "还不满意", null,
                null, null, null), 99L);
        assertEquals("WAITING_CUSTOMER", resolved.getTicketStatus());
        assertEquals(0, resolved.getCustomerConfirmed());
        assertNotNull(resolved.getCustomerFeedbackAt());
        assertEquals("WAITING_CUSTOMER", resolvedDetail.ticket().ticketStatus());

        CrmServiceTicket waiting = ticket(3L, "WAITING_CUSTOMER");
        when(ticketMapper.selectForUpdate(3L, 1L)).thenReturn(waiting);
        var waitingDetail = service.addFeedback(3L, new CrmServiceDtos.FeedbackRequest(1, null, null, "已解决", null,
                null, 0, LocalDateTime.of(2026, 12, 30, 9, 0)), 99L);
        assertEquals("RESOLVED", waiting.getTicketStatus());
        assertEquals("RESOLVED", waitingDetail.ticket().ticketStatus());

        CrmServiceTicket closed = ticket(4L, "CLOSED");
        when(ticketMapper.selectForUpdate(4L, 1L)).thenReturn(closed);
        var closedDetail = service.addFeedback(4L, new CrmServiceDtos.FeedbackRequest(0, 5, "NEUTRAL", "追加反馈", null,
                null, 0, null), 99L);
        assertEquals("CLOSED", closed.getTicketStatus());
        assertEquals("CLOSED", closedDetail.ticket().ticketStatus());
        assertEquals(0, closed.getCustomerConfirmed());

        ArgumentCaptor<CrmServiceFeedback> feedbackCaptor = ArgumentCaptor.forClass(CrmServiceFeedback.class);
        verify(feedbackMapper, times(3)).insert(feedbackCaptor.capture());
        List<CrmServiceFeedback> feedbacks = feedbackCaptor.getAllValues();
        assertEquals(1, feedbacks.get(0).getFeedbackNo());
        assertEquals("还不满意", feedbacks.get(0).getFeedbackContent());
        assertEquals(0, feedbacks.get(0).getNeedFollowup());
        assertNull(feedbacks.get(0).getFollowupAt());
        assertNull(feedbacks.get(0).getFeedbackContactId());
        assertEquals(1, feedbacks.get(1).getFeedbackNo());
        assertEquals(1, feedbacks.get(1).getCustomerConfirmed());
        assertNull(feedbacks.get(1).getFollowupAt());
        assertEquals(1, feedbacks.get(2).getFeedbackNo());
        assertEquals(5, feedbacks.get(2).getSatisfactionScore());
        assertEquals("NEUTRAL", feedbacks.get(2).getSatisfactionLevel());

        ArgumentCaptor<CrmServiceProcess> processCaptor = ArgumentCaptor.forClass(CrmServiceProcess.class);
        verify(processMapper, times(3)).insert(processCaptor.capture());
        assertTrue(processCaptor.getAllValues().get(0).getProcessContent().contains("客户未确认解决"));
        assertEquals("FOLLOWUP", processCaptor.getAllValues().get(1).getProcessType());
    }

    @Test
    void feedbackValidatesWhitelistScoreFlagsContactAndState()
    {
        assertEquals("客户反馈参数不能为空",
                assertThrows(ServiceException.class, () -> service.addFeedback(1L, null, 99L)).getMessage());

        CrmServiceTicket ticket = ticket(1L, "RESOLVED");
        when(ticketMapper.selectForUpdate(1L, 1L)).thenReturn(ticket);
        when(customerContactMapper.selectById(71L)).thenReturn(contact(71L, 11L, 1L));

        assertEquals("满意度等级不合法", assertThrows(ServiceException.class,
                () -> service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(1, 8, "ANGRY", "内容", null, null,
                        null, null), 99L)).getMessage());
        assertEquals("满意度评分须在0到10之间", assertThrows(ServiceException.class,
                () -> service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(1, 11, "SATISFIED", "内容", null,
                        null, null, null), 99L)).getMessage());
        assertEquals("满意度评分须在0到10之间", assertThrows(ServiceException.class,
                () -> service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(1, -1, "SATISFIED", "内容", null,
                        null, null, null), 99L)).getMessage());
        assertEquals("客户确认解决标识仅支持0或1", assertThrows(ServiceException.class,
                () -> service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(2, 8, "SATISFIED", "内容", null,
                        null, null, null), 99L)).getMessage());
        assertEquals("是否需要再次跟进标识仅支持0或1", assertThrows(ServiceException.class,
                () -> service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(1, 8, "SATISFIED", "内容", null,
                        null, 2, null), 99L)).getMessage());
        assertEquals("联系人不存在或不属于该客户", assertThrows(ServiceException.class,
                () -> service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(1, 8, "SATISFIED", "内容", 71L,
                        null, null, null), 99L)).getMessage());
        assertEquals("联系人不存在或不属于该客户", assertThrows(ServiceException.class,
                () -> service.addFeedback(1L, new CrmServiceDtos.FeedbackRequest(1, 8, "SATISFIED", "内容", 72L,
                        null, null, null), 99L)).getMessage());

        CrmServiceTicket pending = ticket(2L, "PENDING");
        when(ticketMapper.selectForUpdate(2L, 1L)).thenReturn(pending);
        assertEquals("当前服务单状态不允许记录客户反馈", assertThrows(ServiceException.class,
                () -> service.addFeedback(2L, new CrmServiceDtos.FeedbackRequest(1, 8, "SATISFIED", "内容", null,
                        null, null, null), 99L)).getMessage());

        verify(feedbackMapper, never()).insert(any(CrmServiceFeedback.class));
        verify(processMapper, never()).insert(any(CrmServiceProcess.class));
        verify(ticketMapper, never()).updateById(any(CrmServiceTicket.class));
    }

    private static CrmServiceTicket ticket(Long id, String status)
    {
        CrmServiceTicket ticket = new CrmServiceTicket();
        ticket.setId(id);
        ticket.setCompanyId(1L);
        ticket.setCustomerId(10L);
        ticket.setTicketNo("CRM-ST-202612-000001");
        ticket.setTicketType("QUALITY");
        ticket.setTicketTitle("原有标题");
        ticket.setProblemPriority("NORMAL");
        ticket.setResponsibleEmployeeId(500L);
        ticket.setDeptId(100L);
        ticket.setTicketStatus(status);
        ticket.setCustomerConfirmed(0);
        ticket.setIsQualityIssue(0);
        ticket.setVersion(1);
        return ticket;
    }

    private static CrmCustomer customer(Long id)
    {
        return customer(id, 1L);
    }

    private static CrmCustomer customer(Long id, Long companyId)
    {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(id);
        customer.setCompanyId(companyId);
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

    private static List<CrmServiceDtos.ItemInput> items()
    {
        return List.of(new CrmServiceDtos.ItemInput(" 外观 ", null, " P001 ", " 产品A ", " 规格A ", " B01 ",
                new BigDecimal("2.5"), " 件 ", " 表面划伤 ", " 换货 "));
    }

    private static CrmServiceDtos.ItemInput item(String description, BigDecimal quantity)
    {
        return new CrmServiceDtos.ItemInput(null, null, null, null, null, null, quantity, null, description, null);
    }

    private static CrmServiceDtos.SaveRequest saveRequest(Long customerId, Long contactId, String ticketType,
            String priority, Long responsibleEmployeeId, Integer isQualityIssue, List<CrmServiceDtos.ItemInput> items,
            Integer version)
    {
        return new CrmServiceDtos.SaveRequest(customerId, contactId, ticketType, " 质量 ", " 问题标题 ",
                " 问题描述 ", " 客户要求 ", null, priority, null, null, null, " B01 ", null, null,
                responsibleEmployeeId, 100L, isQualityIssue, null, null, null, " 备注 ", items, version);
    }

    private static CrmServiceDtos.SaveRequest saveRequestWithTitle(String title)
    {
        return new CrmServiceDtos.SaveRequest(10L, null, "QUALITY", null, title, "描述", null, null, null, null, null,
                null, null, null, null, 500L, 100L, null, null, null, null, null, items(), null);
    }
}
