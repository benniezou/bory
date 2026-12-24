package com.bory.scm.supplier.exception.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.exception.domain.ScmException;
import com.bory.scm.supplier.exception.domain.ScmExceptionAction;
import com.bory.scm.supplier.exception.domain.ScmExceptionAssignment;
import com.bory.scm.supplier.exception.domain.ScmExceptionEscalation;
import com.bory.scm.supplier.exception.domain.ScmExceptionRelation;
import com.bory.scm.supplier.exception.domain.ScmExceptionRule;
import com.bory.scm.supplier.exception.domain.ScmNotification;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ActionCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.AssignmentCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.AssignmentTarget;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.EscalationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ExceptionCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.NotificationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RelationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RuleCreateRequest;
import com.bory.scm.supplier.exception.mapper.ScmExceptionActionMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionAssignmentMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionEscalationMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionRelationMapper;
import com.bory.scm.supplier.exception.mapper.ScmExceptionRuleMapper;
import com.bory.scm.supplier.exception.mapper.ScmNotificationMapper;
import com.bory.scm.supplier.exception.service.IScmExceptionService;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.EscalationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.ExceptionVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.NotificationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.RuleVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;

class ScmExceptionServiceImplTest
{
    private ScmExceptionRuleMapper ruleMapper;
    private ScmExceptionMapper exceptionMapper;
    private ScmExceptionAssignmentMapper assignmentMapper;
    private ScmExceptionActionMapper actionMapper;
    private ScmExceptionEscalationMapper escalationMapper;
    private ScmExceptionRelationMapper relationMapper;
    private ScmNotificationMapper notificationMapper;
    private ScmNumberService numberService;
    private ScmSupplierMapper supplierMapper;
    private IScmExceptionService service;

    @BeforeEach
    void setUp() throws Exception
    {
        initTableInfo(ScmExceptionRule.class);
        initTableInfo(ScmException.class);
        initTableInfo(ScmExceptionAssignment.class);
        initTableInfo(ScmExceptionAction.class);
        initTableInfo(ScmExceptionEscalation.class);
        initTableInfo(ScmExceptionRelation.class);
        initTableInfo(ScmNotification.class);
        ruleMapper = mock(ScmExceptionRuleMapper.class);
        exceptionMapper = mock(ScmExceptionMapper.class);
        assignmentMapper = mock(ScmExceptionAssignmentMapper.class);
        actionMapper = mock(ScmExceptionActionMapper.class);
        escalationMapper = mock(ScmExceptionEscalationMapper.class);
        relationMapper = mock(ScmExceptionRelationMapper.class);
        notificationMapper = mock(ScmNotificationMapper.class);
        numberService = mock(ScmNumberService.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        when(ruleMapper.insert(any(ScmExceptionRule.class))).thenReturn(1);
        when(exceptionMapper.insert(any(ScmException.class))).thenReturn(1);
        when(exceptionMapper.updateById(any(ScmException.class))).thenReturn(1);
        when(assignmentMapper.insert(any(ScmExceptionAssignment.class))).thenReturn(1);
        when(actionMapper.insert(any(ScmExceptionAction.class))).thenReturn(1);
        when(escalationMapper.insert(any(ScmExceptionEscalation.class))).thenReturn(1);
        when(relationMapper.insert(any(ScmExceptionRelation.class))).thenReturn(1);
        when(notificationMapper.insert(any(ScmNotification.class))).thenReturn(1);
        Class<?> impl = Class.forName("com.bory.scm.supplier.exception.service.impl.ScmExceptionServiceImpl");
        service = (IScmExceptionService) impl
                .getConstructor(ScmExceptionRuleMapper.class, ScmExceptionMapper.class,
                        ScmExceptionAssignmentMapper.class, ScmExceptionActionMapper.class,
                        ScmExceptionEscalationMapper.class, ScmExceptionRelationMapper.class,
                        ScmNotificationMapper.class, ScmNumberService.class,
                        ScmSupplierMapper.class)
                .newInstance(ruleMapper, exceptionMapper, assignmentMapper, actionMapper,
                        escalationMapper, relationMapper, notificationMapper, numberService,
                        supplierMapper);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScmSupplier supplier(Long id, String cooperationStatus)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setCooperationStatus(cooperationStatus);
        return supplier;
    }

    private static ScmExceptionRule rule(Long id, String code, int version, String severity)
    {
        ScmExceptionRule rule = new ScmExceptionRule();
        rule.setId(id);
        rule.setRuleCode(code);
        rule.setRuleName("异常规则");
        rule.setVersionNo(version);
        rule.setExceptionType("DELIVERY_DELAY");
        rule.setTriggerEventCode("ASN_DELAY");
        rule.setSeverity(severity);
        rule.setResponseDeadlineMinutes(30);
        rule.setEscalationEnabled(1);
        rule.setRuleStatus("ACTIVE");
        rule.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        rule.setCreatedBy(1L);
        rule.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return rule;
    }

    private static ScmException exception(Long id, String code, String severity, String status)
    {
        ScmException exception = new ScmException();
        exception.setId(id);
        exception.setExceptionCode(code);
        exception.setRuleId(501L);
        exception.setRuleVersionNo(2);
        exception.setSourceSystem("WMS");
        exception.setSourceEventId("EVT-1");
        exception.setExceptionType("DELIVERY_DELAY");
        exception.setSeverity(severity);
        exception.setSupplierId(10L);
        exception.setExceptionTitle("交付延迟");
        exception.setExceptionStatus(status);
        exception.setOccurredAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        exception.setDetectedAt(LocalDateTime.of(2026, 12, 1, 9, 5));
        exception.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 5));
        return exception;
    }

    @Test
    void createRuleVersionAndIntakeFreezesRuleSnapshotWithIdempotency()
    {
        when(ruleMapper.selectLatestByCode("EX_DELAY")).thenReturn(null);
        AtomicReference<ScmExceptionRule> savedRule = new AtomicReference<>();
        when(ruleMapper.insert(any(ScmExceptionRule.class))).thenAnswer(inv -> {
            savedRule.set(inv.getArgument(0));
            return 1;
        });
        RuleVO ruleVO = service.createRule(new RuleCreateRequest("EX_DELAY", "交付延迟异常",
                "DELIVERY_DELAY", "ASN_DELAY", "HIGH", 30, 1, "{\"levels\":[1]}",
                "TPL_DELAY", LocalDateTime.of(2026, 12, 1, 0, 0), null), 1L);
        assertEquals(1, ruleVO.versionNo());
        assertEquals("ACTIVE", ruleVO.ruleStatus());
        assertEquals(1L, ruleVO.createdBy());
        verify(ruleMapper).insert(any(ScmExceptionRule.class));

        when(ruleMapper.selectById(501L)).thenReturn(rule(501L, "EX_DELAY", 2, "HIGH"));
        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, "ACTIVE"));
        when(exceptionMapper.selectBySourceEvent("WMS", "EVT-1", 501L)).thenReturn(null);
        when(numberService.next(eq("SCM_EXCEPTION"), anyLong())).thenReturn("SCM-EX-202612-000001");
        AtomicReference<ScmException> savedException = new AtomicReference<>();
        when(exceptionMapper.insert(any(ScmException.class))).thenAnswer(inv -> {
            savedException.set(inv.getArgument(0));
            return 1;
        });
        LocalDateTime detectedAt = LocalDateTime.of(2026, 12, 5, 10, 0);
        ExceptionVO created = service.createException(new ExceptionCreateRequest(501L, "WMS",
                "EVT-1", "v2", 10L, "ASN", "1001", "交付延迟",
                "供应商 ASN 超过预约时间", LocalDateTime.of(2026, 12, 5, 9, 30), detectedAt));
        assertEquals("SCM-EX-202612-000001", created.exceptionCode());
        assertEquals(2, created.ruleVersionNo());
        assertEquals("HIGH", created.severity());
        assertEquals("DELIVERY_DELAY", created.exceptionType());
        assertEquals("OPEN", created.exceptionStatus());
        assertEquals(detectedAt.plusMinutes(30), created.responseDeadlineAt());
        verify(exceptionMapper).insert(any(ScmException.class));

        when(exceptionMapper.selectBySourceEvent("WMS", "EVT-1", 501L))
                .thenReturn(savedException.get());
        ExceptionVO replay = service.createException(new ExceptionCreateRequest(501L, "WMS",
                "EVT-1", "v2", 10L, "ASN", "1001", "交付延迟",
                "供应商 ASN 超过预约时间", LocalDateTime.of(2026, 12, 5, 9, 30), detectedAt));
        assertEquals(created.id(), replay.id());
        verify(exceptionMapper, times(1)).insert(any(ScmException.class));
        verify(numberService, times(1)).next(eq("SCM_EXCEPTION"), anyLong());
    }

    @Test
    void assignmentActionAndEscalationPreserveRoundsAndSeverityHistory()
    {
        ScmException exception = exception(700L, "SCM-EX-1", "MEDIUM", "OPEN");
        when(exceptionMapper.selectByIdForUpdate(700L)).thenReturn(exception);
        when(assignmentMapper.selectMaxRound(700L)).thenReturn(0);
        AtomicReference<ScmExceptionAssignment> assigned = new AtomicReference<>();
        when(assignmentMapper.insert(any(ScmExceptionAssignment.class))).thenAnswer(inv -> {
            ScmExceptionAssignment row = inv.getArgument(0);
            if (assigned.get() == null)
            {
                assigned.set(row);
            }
            return 1;
        });
        LocalDateTime assignedAt = LocalDateTime.of(2026, 12, 5, 11, 0);
        service.assignException(700L, new AssignmentCreateRequest(List.of(
                new AssignmentTarget("INTERNAL", "201"),
                new AssignmentTarget("SUPPLIER", "CONTACT-1")), "OWNER", "首次分派"),
                assignedAt, 1L);
        assertEquals(1, assigned.get().getAssignmentRound());
        assertEquals("ASSIGNED", assigned.get().getAssignmentStatus());
        assertEquals(1L, assigned.get().getAssignedBy());
        verify(assignmentMapper, times(2)).insert(any(ScmExceptionAssignment.class));

        when(actionMapper.selectMaxActionNo(700L)).thenReturn(2);
        AtomicReference<ScmExceptionAction> action = new AtomicReference<>();
        when(actionMapper.insert(any(ScmExceptionAction.class))).thenAnswer(inv -> {
            action.set(inv.getArgument(0));
            return 1;
        });
        LocalDateTime actionAt = assignedAt.plusMinutes(10);
        service.appendAction(700L, new ActionCreateRequest("INVESTIGATION", "核查原因",
                "核查库存与运输", "等待仓库反馈", 9001L, actionAt), "INTERNAL", "201");
        assertEquals(3, action.get().getActionNo());
        assertEquals("INTERNAL", action.get().getOperatorType());
        assertEquals(actionAt, action.get().getOccurredAt());

        when(escalationMapper.selectMaxRound(700L)).thenReturn(0);
        AtomicReference<ScmExceptionEscalation> escalation = new AtomicReference<>();
        when(escalationMapper.insert(any(ScmExceptionEscalation.class))).thenAnswer(inv -> {
            escalation.set(inv.getArgument(0));
            return 1;
        });
        LocalDateTime escalatedAt = assignedAt.plusMinutes(30);
        EscalationVO escalated = service.escalateException(700L,
                new EscalationCreateRequest("HIGH", "超过处理时限", "TIMEOUT"), 2L, escalatedAt);
        assertEquals(1, escalated.escalationRound());
        assertEquals("MEDIUM", escalated.previousSeverity());
        assertEquals("HIGH", escalated.newSeverity());
        assertEquals("PENDING", escalated.notificationStatus());
        assertEquals("HIGH", exception.getSeverity());
        verify(exceptionMapper).updateById(exception);
    }

    @Test
    void relateExceptionRejectsSelfDuplicateAndCausalCycle()
    {
        ScmException source = exception(700L, "SCM-EX-1", "MEDIUM", "OPEN");
        ScmException related = exception(701L, "SCM-EX-2", "MEDIUM", "OPEN");
        when(exceptionMapper.selectById(700L)).thenReturn(source);
        when(exceptionMapper.selectById(701L)).thenReturn(related);

        ServiceException self = assertThrows(ServiceException.class,
                () -> service.relateException(700L,
                        new RelationCreateRequest(700L, "RELATED", null), 1L,
                        LocalDateTime.of(2026, 12, 5, 11, 0)));
        assertEquals("异常不能关联自身", self.getMessage());

        when(relationMapper.selectByTriple(700L, 701L, "RELATED"))
                .thenReturn(new ScmExceptionRelation());
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.relateException(700L,
                        new RelationCreateRequest(701L, "RELATED", null), 1L,
                        LocalDateTime.of(2026, 12, 5, 11, 0)));
        assertEquals("异常关联关系已存在", duplicate.getMessage());

        when(relationMapper.selectByTriple(700L, 701L, "CAUSED_BY")).thenReturn(null);
        ScmExceptionRelation reverse = new ScmExceptionRelation();
        reverse.setExceptionId(701L);
        reverse.setRelatedExceptionId(700L);
        reverse.setRelationType("CAUSED_BY");
        when(relationMapper.selectByExceptionAndType(701L, "CAUSED_BY"))
                .thenReturn(List.of(reverse));
        ServiceException cycle = assertThrows(ServiceException.class,
                () -> service.relateException(700L,
                        new RelationCreateRequest(701L, "CAUSED_BY", null), 1L,
                        LocalDateTime.of(2026, 12, 5, 11, 0)));
        assertEquals("异常因果关系不能成环", cycle.getMessage());

        when(relationMapper.selectByExceptionAndType(701L, "RELATED")).thenReturn(List.of());
        when(relationMapper.selectByTriple(700L, 701L, "RELATED")).thenReturn(null);
        service.relateException(700L, new RelationCreateRequest(701L, "RELATED", "同批次"),
                1L, LocalDateTime.of(2026, 12, 5, 11, 0));
        verify(relationMapper).insert(any(ScmExceptionRelation.class));
    }

    @Test
    void createNotificationGeneratesCodeAndPersistsBusinessReference()
    {
        when(numberService.next(eq("SCM_NOTIFICATION"), anyLong()))
                .thenReturn("SCM-NT-202612-000001");
        AtomicReference<ScmNotification> saved = new AtomicReference<>();
        when(notificationMapper.insert(any(ScmNotification.class))).thenAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return 1;
        });
        NotificationVO created = service.createNotification(new NotificationCreateRequest(
                "EXCEPTION_ESCALATED", "EXCEPTION", "700", 10L, "异常升级提醒",
                "异常已升级为 HIGH", "TPL_ESCALATION", "HIGH",
                LocalDateTime.of(2026, 12, 5, 12, 0)));
        assertNotNull(created.id());
        assertEquals("SCM-NT-202612-000001", created.notificationCode());
        assertEquals("PENDING", created.notificationStatus());
        assertEquals("HIGH", created.priority());
        assertEquals(10L, saved.get().getSupplierId());
        verify(notificationMapper).insert(any(ScmNotification.class));
    }
}
