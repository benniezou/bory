package com.bory.gad.base.audit;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseTestSupport;
import com.bory.gad.base.audit.domain.GadOperationAudit;
import com.bory.gad.base.audit.dto.AuditQuery;
import com.bory.gad.base.audit.mapper.GadOperationAuditMapper;
import com.bory.gad.base.audit.service.impl.OperationAuditServiceImpl;
import com.bory.gad.base.audit.vo.OperationAuditVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公共操作审计：record 必填项校验与 operatedAt 缺省补全、分页必须带公司、
 * 视图映射格式化、详情缺失拒绝。
 */
class OperationAuditServiceImplGuardTest {

    private GadOperationAuditMapper auditMapper;

    private OperationAuditServiceImpl service;

    @BeforeAll
    static void initTables() {
        BaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        auditMapper = mock(GadOperationAuditMapper.class);
        service = new OperationAuditServiceImpl(auditMapper);
    }

    private GadOperationAudit audit() {
        GadOperationAudit log = new GadOperationAudit();
        log.setCompanyId(1L);
        log.setBusinessDomain("base");
        log.setBusinessType("GAD_CONTRACT");
        log.setBusinessId(88L);
        log.setActionCode("UPDATE");
        log.setBeforeSnapshot("{\"status\":\"ACTIVE\"}");
        log.setAfterSnapshot("{\"status\":\"CLOSED\"}");
        log.setChangeReason("合同履约完毕");
        log.setOperatorId(2L);
        log.setOperatorName("user-2");
        return log;
    }

    @Test
    void record_setsOperatedAtAndReturnsId() {
        when(auditMapper.insert(any(GadOperationAudit.class))).thenAnswer(invocation -> {
            GadOperationAudit log = invocation.getArgument(0);
            log.setId(700L);
            return 1;
        });
        GadOperationAudit log = audit();
        assertNull(log.getOperatedAt());

        Long id = service.record(log);

        assertEquals(700L, id);
        assertNotNull(log.getOperatedAt());
        ArgumentCaptor<GadOperationAudit> captor = ArgumentCaptor.forClass(GadOperationAudit.class);
        verify(auditMapper).insert(captor.capture());
        GadOperationAudit saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("base", saved.getBusinessDomain());
        assertEquals("UPDATE", saved.getActionCode());
        assertNotNull(saved.getOperatedAt());
    }

    @Test
    void record_requiresMandatoryFields() {
        GadOperationAudit noCompany = audit();
        noCompany.setCompanyId(null);
        ServiceException ex1 = assertThrows(ServiceException.class, () -> service.record(noCompany));
        assertTrue(ex1.getMessage().contains("公司ID不能为空"));

        GadOperationAudit noDomain = audit();
        noDomain.setBusinessDomain("  ");
        ServiceException ex2 = assertThrows(ServiceException.class, () -> service.record(noDomain));
        assertTrue(ex2.getMessage().contains("业务域不能为空"));

        GadOperationAudit noAction = audit();
        noAction.setActionCode(null);
        ServiceException ex3 = assertThrows(ServiceException.class, () -> service.record(noAction));
        assertTrue(ex3.getMessage().contains("操作类型编码不能为空"));

        GadOperationAudit noOperator = audit();
        noOperator.setOperatorId(null);
        ServiceException ex4 = assertThrows(ServiceException.class, () -> service.record(noOperator));
        assertTrue(ex4.getMessage().contains("操作人ID不能为空"));

        ServiceException exNull = assertThrows(ServiceException.class, () -> service.record(null));
        assertTrue(exNull.getMessage().contains("审计记录不能为空"));

        verify(auditMapper, never()).insert(any(GadOperationAudit.class));
    }

    @Test
    void page_requiresCompanyAndMapsRecords() {
        AuditQuery missing = new AuditQuery();
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(missing));
        assertTrue(ex.getMessage().contains("缺少公司ID"));

        AuditQuery query = new AuditQuery();
        query.setCompanyId(1L);
        query.setOperatorName("user");
        Page<GadOperationAudit> source = new Page<>(1L, 10L, 1L);
        GadOperationAudit row = audit();
        row.setId(700L);
        row.setOperatedAt(LocalDateTime.of(2026, 12, 17, 10, 0, 0));
        source.setRecords(List.of(row));
        when(auditMapper.selectPage(any(), any())).thenReturn(source);

        IPage<OperationAuditVO> result = service.page(query);

        assertEquals(1, result.getRecords().size());
        OperationAuditVO vo = result.getRecords().get(0);
        assertEquals("700", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("88", vo.getBusinessId());
        assertEquals("2", vo.getOperatorId());
        assertEquals("UPDATE", vo.getActionCode());
        assertEquals("2026-12-17 10:00:00", vo.getOperatedAt());
        verify(auditMapper).selectPage(any(), any());
    }

    @Test
    void detail_rejectsMissingRecordAndMapsExisting() {
        when(auditMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 700L));

        assertTrue(ex.getMessage().contains("操作审计记录不存在或无权访问"));

        GadOperationAudit row = audit();
        row.setId(700L);
        row.setOperatedAt(LocalDateTime.of(2026, 12, 17, 10, 0, 0));
        when(auditMapper.selectOne(any())).thenReturn(row);

        OperationAuditVO vo = service.detail(1L, 700L);

        assertEquals("700", vo.getId());
        assertEquals("base", vo.getBusinessDomain());
        assertEquals("GAD_CONTRACT", vo.getBusinessType());
        assertEquals("{\"status\":\"CLOSED\"}", vo.getAfterSnapshot());
        assertEquals("2026-12-17 10:00:00", vo.getOperatedAt());
    }
}
