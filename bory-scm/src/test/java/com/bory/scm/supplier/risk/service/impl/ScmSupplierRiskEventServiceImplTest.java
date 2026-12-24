package com.bory.scm.supplier.risk.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEventAction;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventActionRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventStatusRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventActionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskHardTriggerRuleMapper;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventActionVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.EventVO;

class ScmSupplierRiskEventServiceImplTest
{
    private ScmSupplierRiskEventMapper eventMapper;
    private ScmSupplierRiskEventActionMapper actionMapper;
    private ScmSupplierRiskHardTriggerRuleMapper triggerMapper;
    private ScmNumberService numberService;
    private ScmSupplierRiskEventServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierRiskEvent.class);
        initTableInfo(ScmSupplierRiskEventAction.class);
        eventMapper = mock(ScmSupplierRiskEventMapper.class);
        actionMapper = mock(ScmSupplierRiskEventActionMapper.class);
        triggerMapper = mock(ScmSupplierRiskHardTriggerRuleMapper.class);
        numberService = mock(ScmNumberService.class);
        when(eventMapper.insert(any(ScmSupplierRiskEvent.class))).thenReturn(1);
        when(eventMapper.updateById(any(ScmSupplierRiskEvent.class))).thenReturn(1);
        when(actionMapper.insert(any(ScmSupplierRiskEventAction.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_RISK_EVENT"), anyLong()))
                .thenReturn("SCM-RE-202612-000001");
        when(triggerMapper.selectActiveRules()).thenReturn(List.of());
        service = new ScmSupplierRiskEventServiceImpl(eventMapper, actionMapper, triggerMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static EventCreateRequest request(String sourceSystem, String sourceEventId)
    {
        return new EventCreateRequest("FRAUD", "SUPPLIER", 10L, 10L, sourceSystem, sourceEventId, null,
                "CRITICAL", "供应商涉嫌欺诈", "描述", LocalDateTime.of(2026, 12, 20, 10, 0), null, null);
    }

    @Test
    void externalSourceEventIsIdempotentBySourceSystemAndSourceEventId()
    {
        ScmSupplierRiskEvent existing = new ScmSupplierRiskEvent();
        existing.setId(500L);
        existing.setEventCode("SCM-RE-OLD");
        existing.setEventType("FRAUD");
        existing.setTargetType("SUPPLIER");
        existing.setTargetId(10L);
        existing.setSupplierId(10L);
        existing.setSourceSystem("QMS");
        existing.setSourceEventId("EVT-1");
        existing.setEventLevel("CRITICAL");
        existing.setEventTitle("重复事件");
        existing.setEventStatus("OPEN");
        existing.setHardTriggerFlag(0);
        existing.setOccurredAt(LocalDateTime.now());
        existing.setDetectedAt(LocalDateTime.now());
        existing.setCreatedAt(LocalDateTime.now());
        when(eventMapper.selectBySource("QMS", "EVT-1")).thenReturn(existing);

        EventVO result = service.createEvent(request("qms", "EVT-1"), 99L);

        assertEquals("SCM-RE-OLD", result.eventCode());
        verify(eventMapper, never()).insert(any(ScmSupplierRiskEvent.class));
        verify(numberService, never()).next(eq("SCM_SUPPLIER_RISK_EVENT"), anyLong());
    }

    @Test
    void manualEventGeneratesNonEmptySourceEventIdAndDetectsHardTrigger()
    {
        ScmSupplierRiskHardTriggerRule trigger = new ScmSupplierRiskHardTriggerRule();
        trigger.setId(5L);
        trigger.setTriggerCode("FRAUD_TRIGGER");
        trigger.setTargetType("SUPPLIER");
        trigger.setEventType("FRAUD");
        trigger.setTriggerCondition("{\"eventLevels\":[\"CRITICAL\"]}");
        trigger.setTriggeredLevel("CRITICAL");
        trigger.setActionCode("BLOCK_NEW_PURCHASE");
        trigger.setEmergencyFlag(1);
        trigger.setApprovalRequired(1);
        trigger.setRuleStatus("ACTIVE");
        when(triggerMapper.selectActiveRules()).thenReturn(List.of(trigger));

        EventVO result = service.createEvent(request(null, null), 99L);

        ArgumentCaptor<ScmSupplierRiskEvent> cap = ArgumentCaptor.forClass(ScmSupplierRiskEvent.class);
        verify(eventMapper).insert(cap.capture());
        ScmSupplierRiskEvent event = cap.getValue();
        assertNotNull(event.getId());
        assertEquals("SCM-RE-202612-000001", event.getEventCode());
        assertEquals("MANUAL", event.getSourceSystem());
        assertTrue(event.getSourceEventId().startsWith("MANUAL-"));
        assertTrue(event.getSourceEventId().endsWith(String.valueOf(event.getId())));
        assertEquals("OPEN", event.getEventStatus());
        assertEquals(1, event.getHardTriggerFlag());
        assertNotNull(event.getOccurredAt());
        assertNotNull(event.getDetectedAt());
        assertEquals("OPEN", result.eventStatus());
        verify(numberService).next("SCM_SUPPLIER_RISK_EVENT", event.getId());
    }

    @Test
    void externalEventWithoutSourceEventIdIsRejected()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createEvent(request("QMS", " "), 99L));
        assertEquals("外部来源风险事件缺少来源事件ID", ex.getMessage());
    }

    @Test
    void addEventActionAppendsSequenceAndPreservesPortalOperatorIdentity()
    {
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        event.setEventStatus("OPEN");
        when(eventMapper.selectByIdForUpdate(70L)).thenReturn(event);
        when(actionMapper.selectMaxActionNo(70L)).thenReturn(2);

        EventActionVO result = service.addEventAction(70L, new EventActionRequest("INVESTIGATE",
                "COMPLETED", "已核查", "SUPPLIER_PORTAL", "portal-123", null), 99L);

        ArgumentCaptor<ScmSupplierRiskEventAction> cap = ArgumentCaptor.forClass(
                ScmSupplierRiskEventAction.class);
        verify(actionMapper).insert(cap.capture());
        ScmSupplierRiskEventAction action = cap.getValue();
        assertNotNull(action.getId());
        assertEquals(70L, action.getRiskEventId());
        assertEquals(3, action.getActionNo());
        assertEquals("INVESTIGATE", action.getActionType());
        assertEquals("COMPLETED", action.getActionResult());
        assertEquals("SUPPLIER_PORTAL", action.getOperatorType());
        assertEquals("portal-123", action.getOperatorId());
        assertNotNull(action.getOperatedAt());
        assertNotNull(action.getCreatedAt());
        assertEquals(3, result.actionNo());
        assertEquals("portal-123", result.operatorId());
    }

    @Test
    void internalActionRejectsNonNumericOperatorId()
    {
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        when(eventMapper.selectByIdForUpdate(70L)).thenReturn(event);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.addEventAction(70L, new EventActionRequest("INVESTIGATE", "COMPLETED",
                        "x", "INTERNAL", "portal-123", null), 99L));
        assertEquals("内部操作人标识必须为数字用户ID", ex.getMessage());
    }

    @Test
    void closingRiskEventSetsClosedAtAndDoesNotAllowReopen()
    {
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        event.setEventStatus("RESOLVED");
        when(eventMapper.selectByIdForUpdate(70L)).thenReturn(event);

        service.changeEventStatus(70L, new EventStatusRequest("CLOSED", "完成"), 99L);
        assertEquals("CLOSED", event.getEventStatus());
        assertNotNull(event.getClosedAt());
        verify(eventMapper).updateById(event);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeEventStatus(70L, new EventStatusRequest("OPEN", null), 99L));
        assertEquals("风险事件状态不允许从 CLOSED 变更为 OPEN", ex.getMessage());
    }
}
