package com.bory.gad.dorm.maintenance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceConstants;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.domain.DormMaintenanceLine;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineReplaceRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineRequest;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceLineMapper;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceMapper;
import com.bory.gad.dorm.maintenance.service.impl.DormMaintenanceLineServiceImpl;
import com.bory.gad.dorm.maintenance.service.impl.DormMaintenanceLineTxService;
import com.bory.gad.dorm.maintenance.vo.DormMaintenanceLineVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 维修费用明细守卫：父维修单公司归属与可编辑状态限制（REPORTED/ASSIGNED/IN_PROGRESS），
 * 行号在维修单内唯一（自动取最大+1、替换重复拦截），币种/数量/金额校验，
 * 业务历史记入 BUSINESS_MAINTENANCE(businessId=maintenanceId)、审计业务类型 GAD_DORM_MAINTENANCE_LINE。
 */
class DormMaintenanceLineGuardTest extends DormMaintenanceGuardTestBase {

    private DormMaintenanceLineMapper lineMapper;

    private DormMaintenanceMapper maintenanceMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormMaintenanceLineServiceImpl service;

    @BeforeEach
    void setUp() {
        lineMapper = mock(DormMaintenanceLineMapper.class);
        maintenanceMapper = mock(DormMaintenanceMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormMaintenanceLineTxService realTx = new DormMaintenanceLineTxService(lineMapper, businessHistoryService,
                auditTrail, idempotencyGuard);
        service = new DormMaintenanceLineServiceImpl(realTx, lineMapper, maintenanceMapper, idempotencyGuard,
                companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(lineMapper.insert(any(DormMaintenanceLine.class))).thenAnswer(invocation -> {
            DormMaintenanceLine entity = invocation.getArgument(0);
            entity.setId(3001L);
            return 1;
        });
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.delete(any())).thenReturn(1);
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "REPORTED"));
    }

    private static DormMaintenance maintenance(long id, long companyId, String status) {
        DormMaintenance maintenance = new DormMaintenance();
        maintenance.setId(id);
        maintenance.setCompanyId(companyId);
        maintenance.setMaintenanceNo("GAD-DM000009");
        maintenance.setBuildingId(10L);
        maintenance.setRoomId(20L);
        maintenance.setMaintenanceType("ELECTRIC");
        maintenance.setPriority("NORMAL");
        maintenance.setProblemDescription("灯管损坏");
        maintenance.setStatus(status);
        maintenance.setCreatedBy(7L);
        maintenance.setAssignedTo(8L);
        return maintenance;
    }

    private static DormMaintenanceLine line(long id, long maintenanceId, int lineNo) {
        DormMaintenanceLine line = new DormMaintenanceLine();
        line.setId(id);
        line.setMaintenanceId(maintenanceId);
        line.setLineNo(lineNo);
        line.setLineType("MATERIAL");
        line.setItemName("水龙头");
        line.setQuantity(new BigDecimal("2"));
        line.setUnitPrice(new BigDecimal("15"));
        line.setAmount(new BigDecimal("30"));
        line.setCurrencyCode("CNY");
        return line;
    }

    private static DormMaintenanceLineRequest lineRequest(Integer lineNo) {
        DormMaintenanceLineRequest request = new DormMaintenanceLineRequest();
        request.setCompanyId(1L);
        request.setMaintenanceId(1001L);
        request.setLineNo(lineNo);
        request.setLineType("material");
        request.setItemName(" 水龙头 ");
        request.setQuantity(new BigDecimal("2"));
        request.setUnitPrice(new BigDecimal("15"));
        request.setAmount(new BigDecimal("30"));
        request.setCurrencyCode("cny");
        return request;
    }

    private static DormMaintenanceLineReplaceRequest replaceRequest(DormMaintenanceLineRequest... items) {
        DormMaintenanceLineReplaceRequest request = new DormMaintenanceLineReplaceRequest();
        request.setCompanyId(1L);
        request.setMaintenanceId(1001L);
        request.setItems(items == null ? null : List.of(items));
        return request;
    }

    @Test
    void add_lineNoDuplicateAndAutoIncrement_andFieldValidation() {
        when(lineMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicate = assertThrows(ServiceException.class, () -> service.add(lineRequest(1), "k"));
        assertEquals("费用明细行号已存在：1", duplicate.getMessage());
        when(lineMapper.selectCount(any())).thenReturn(0L);

        when(lineMapper.selectList(any())).thenReturn(List.of(line(3002L, 1001L, 2)));
        String id = service.add(lineRequest(null), "k");
        assertEquals("3001", id);
        verify(companyScopeResolver, org.mockito.Mockito.atLeastOnce()).assertWritable(2L, 1L);
        ArgumentCaptor<DormMaintenanceLine> lineCaptor = ArgumentCaptor.forClass(DormMaintenanceLine.class);
        verify(lineMapper).insert(lineCaptor.capture());
        DormMaintenanceLine saved = lineCaptor.getValue();
        assertEquals(1001L, saved.getMaintenanceId());
        assertEquals(3, saved.getLineNo());
        assertEquals("MATERIAL", saved.getLineType());
        assertEquals("水龙头", saved.getItemName());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(new BigDecimal("30"), saved.getAmount());

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(1001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                anyString(), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"lineNo\":3"));
        assertTrue(afterCaptor.getValue().contains("\"itemName\":\"水龙头\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE_LINE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("REPORTED"), eq("REPORTED"),
                eq(DormMaintenanceConstants.ACTION_ADD), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_LINE_ADD_REASON));
        verify(idempotencyGuard).record(eq(DormMaintenanceConstants.BIZ_MAINTENANCE_LINE), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));

        DormMaintenanceLineRequest badType = lineRequest(5);
        badType.setLineType("food");
        assertEquals("费用类型不正确：FOOD",
                assertThrows(ServiceException.class, () -> service.add(badType, "k2")).getMessage());
        DormMaintenanceLineRequest blankName = lineRequest(5);
        blankName.setItemName("  ");
        assertEquals("项目名称不能为空",
                assertThrows(ServiceException.class, () -> service.add(blankName, "k2")).getMessage());
        DormMaintenanceLineRequest zeroQty = lineRequest(5);
        zeroQty.setQuantity(BigDecimal.ZERO);
        assertEquals("数量必须大于 0",
                assertThrows(ServiceException.class, () -> service.add(zeroQty, "k2")).getMessage());
        DormMaintenanceLineRequest negativeAmount = lineRequest(5);
        negativeAmount.setAmount(new BigDecimal("-1"));
        assertEquals("金额不能为负数",
                assertThrows(ServiceException.class, () -> service.add(negativeAmount, "k2")).getMessage());
        DormMaintenanceLineRequest noCurrency = lineRequest(5);
        noCurrency.setAmount(null);
        noCurrency.setCurrencyCode(null);
        assertEquals("存在单价或金额时必须填写币种",
                assertThrows(ServiceException.class, () -> service.add(noCurrency, "k2")).getMessage());
        DormMaintenanceLineRequest zeroLineNo = lineRequest(0);
        assertEquals("费用明细行号必须大于 0",
                assertThrows(ServiceException.class, () -> service.add(zeroLineNo, "k2")).getMessage());
    }

    @Test
    void add_parentCompanyAndEditableStatusGuard() {
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 2L, "REPORTED"));
        assertEquals("维修单不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.add(lineRequest(null), "k")).getMessage());

        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "COMPLETED"));
        assertEquals("仅待受理/已指派/维修中状态的维修单可维护费用明细",
                assertThrows(ServiceException.class, () -> service.add(lineRequest(null), "k")).getMessage());
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "VERIFIED"));
        assertEquals("仅待受理/已指派/维修中状态的维修单可维护费用明细",
                assertThrows(ServiceException.class, () -> service.add(lineRequest(null), "k")).getMessage());

        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "ASSIGNED"));
        assertEquals("3001", service.add(lineRequest(null), "k"));
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "IN_PROGRESS"));
        assertEquals("3001", service.add(lineRequest(null), "k2"));
        verify(lineMapper, times(2)).insert(any(DormMaintenanceLine.class));
    }

    @Test
    void update_guardsOwnershipLineNoAndParentStatus() {
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 1001L, 1));

        DormMaintenanceLineRequest wrongParent = lineRequest(1);
        wrongParent.setMaintenanceId(2001L);
        assertEquals("费用明细所属维修单不允许修改",
                assertThrows(ServiceException.class, () -> service.update(3001L, wrongParent, "k")).getMessage());

        when(lineMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.update(3001L, lineRequest(2), "k"));
        assertEquals("费用明细行号已存在：2", duplicate.getMessage());
        when(lineMapper.selectCount(any())).thenReturn(0L);

        DormMaintenanceLineRequest request = lineRequest(2);
        request.setItemName(" 水管 ");
        request.setUnitPrice(new BigDecimal("25"));
        request.setAmount(new BigDecimal("50"));
        service.update(3001L, request, "k");
        verify(lineMapper).update(isNull(), any());
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(1001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), anyString(), afterCaptor.capture(), anyString(), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"lineNo\":2"));
        assertTrue(afterCaptor.getValue().contains("\"itemName\":\"水管\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE_LINE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("REPORTED"), eq("REPORTED"),
                eq(DormMaintenanceConstants.ACTION_UPDATE), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_LINE_UPDATE_REASON));

        when(lineMapper.selectById(3999L)).thenReturn(null);
        assertEquals("费用明细不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.update(3999L, lineRequest(1), "k")).getMessage());

        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 2L, "REPORTED"));
        assertEquals("维修单不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.update(3001L, lineRequest(1), "k")).getMessage());

        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "COMPLETED"));
        assertEquals("仅待受理/已指派/维修中状态的维修单可维护费用明细",
                assertThrows(ServiceException.class, () -> service.update(3001L, lineRequest(1), "k")).getMessage());
    }

    @Test
    void delete_andReplace_batchDuplicateAndReplay() {
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 1001L, 1));
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "COMPLETED"));
        assertEquals("仅待受理/已指派/维修中状态的维修单可维护费用明细",
                assertThrows(ServiceException.class, () -> service.delete(1L, 3001L, "k")).getMessage());
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "REPORTED"));

        service.delete(1L, 3001L, "k");
        verify(lineMapper).delete(any());
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE_LINE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("REPORTED"), eq("REPORTED"),
                eq(DormMaintenanceConstants.ACTION_DELETE), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_LINE_DELETE_REASON));
        verify(idempotencyGuard).record(eq(DormMaintenanceConstants.BIZ_MAINTENANCE_LINE), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));

        ServiceException duplicateBatch = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(lineRequest(1), lineRequest(1)), "k2"));
        assertEquals("费用明细行号重复：1", duplicateBatch.getMessage());
        DormMaintenanceLineReplaceRequest nullItem = replaceRequest();
        nullItem.setItems(java.util.Arrays.asList((DormMaintenanceLineRequest) null));
        assertEquals("费用明细不能为空",
                assertThrows(ServiceException.class, () -> service.replace(nullItem, "k2")).getMessage());

        clearInvocations(lineMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(3001L, 1001L, 1)));
        int replaced = service.replace(replaceRequest(lineRequest(null), lineRequest(2)), "k2");
        assertEquals(2, replaced);
        verify(lineMapper).delete(any());
        verify(lineMapper, times(2)).insert(any(DormMaintenanceLine.class));
        ArgumentCaptor<DormMaintenanceLine> lineCaptor = ArgumentCaptor.forClass(DormMaintenanceLine.class);
        verify(lineMapper, times(2)).insert(lineCaptor.capture());
        assertEquals(1, lineCaptor.getAllValues().get(0).getLineNo());
        assertEquals(2, lineCaptor.getAllValues().get(1).getLineNo());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(1001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                anyString(), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"lineNo\":1"));
        assertTrue(afterCaptor.getValue().contains("\"itemName\":\"水龙头\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE_LINE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("REPORTED"), eq("REPORTED"),
                eq(DormMaintenanceConstants.ACTION_REPLACE), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_LINE_REPLACE_REASON));
        verify(idempotencyGuard).record(eq(DormMaintenanceConstants.BIZ_MAINTENANCE_LINE), eq("k2"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "COMPLETED"));
        assertEquals("仅待受理/已指派/维修中状态的维修单可维护费用明细",
                assertThrows(ServiceException.class,
                        () -> service.replace(replaceRequest(lineRequest(null)), "k")).getMessage());

        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "REPORTED"));
        clearInvocations(lineMapper, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        when(lineMapper.selectCount(any())).thenReturn(2L);
        assertEquals(2, service.replace(replaceRequest(lineRequest(null)), "k2"));
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(DormMaintenanceLine.class));
    }

    @Test
    void pageAndDetail_enforceParentOwnershipAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class, () -> service.page(null)).getMessage());

        DormMaintenanceLineQuery missingMaintenance = new DormMaintenanceLineQuery();
        missingMaintenance.setCompanyId(1L);
        assertEquals("维修单ID不能为空",
                assertThrows(ServiceException.class, () -> service.page(missingMaintenance)).getMessage());

        DormMaintenanceLineQuery query = new DormMaintenanceLineQuery();
        query.setCompanyId(1L);
        query.setMaintenanceId(1001L);
        query.setLineType("material");
        query.setKeyword("水龙");
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "REPORTED"));
        Page<DormMaintenanceLine> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(line(3001L, 1001L, 1)));
        when(lineMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormMaintenanceLineVO row = result.getRecords().get(0);
        assertEquals("3001", row.getId());
        assertEquals("1001", row.getMaintenanceId());
        assertEquals(1, row.getLineNo());
        assertEquals("2", row.getQuantity());
        assertEquals("15", row.getUnitPrice());
        assertEquals("30", row.getAmount());
        assertEquals("CNY", row.getCurrencyCode());

        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 2L, "REPORTED"));
        assertEquals("维修单不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.page(query)).getMessage());

        when(lineMapper.selectById(3001L)).thenReturn(null);
        assertEquals("费用明细不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 3001L)).getMessage());
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 1001L, 1));
        assertEquals("维修单不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 3001L)).getMessage());
        when(maintenanceMapper.selectById(1001L)).thenReturn(maintenance(1001L, 1L, "REPORTED"));
        DormMaintenanceLineVO detail = service.detail(1L, 3001L);
        assertEquals("3001", detail.getId());
        assertEquals("1001", detail.getMaintenanceId());
        assertEquals("水龙头", detail.getItemName());
        assertEquals("30", detail.getAmount());
    }
}
