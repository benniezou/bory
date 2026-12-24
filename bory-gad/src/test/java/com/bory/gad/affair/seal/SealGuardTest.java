package com.bory.gad.affair.seal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.dto.SealStatusRequest;
import com.bory.gad.affair.seal.dto.SealUpsertRequest;
import com.bory.gad.affair.seal.mapper.SealHistoryQueryMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealReferenceQueryMapper;
import com.bory.gad.affair.seal.service.impl.SealServiceImpl;
import com.bory.gad.affair.seal.service.impl.SealTxService;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * ADM-09 V2.1 印章档案守卫：编码自动生成且不可手工指定/修改、保管人仅存员工ID、
 * 状态机 ACTIVE/DISABLED/LOST/REVOKED、状态历史留痕。
 */
class SealGuardTest extends Affair2BGuardTestBase {

    private SealTxService txService;

    private SealMapper sealMapper;

    private SealReferenceQueryMapper referenceMapper;

    private SealHistoryQueryMapper historyQueryMapper;

    private SealFileSupport fileSupport;

    private IdempotencyGuard idempotencyGuard;

    private SealServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(SealTxService.class);
        sealMapper = mock(SealMapper.class);
        referenceMapper = mock(SealReferenceQueryMapper.class);
        historyQueryMapper = mock(SealHistoryQueryMapper.class);
        fileSupport = mock(SealFileSupport.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        service = new SealServiceImpl(txService, sealMapper, referenceMapper, historyQueryMapper,
                fileSupport, idempotencyGuard);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(referenceMapper.countEmployee(anyLong())).thenReturn(1);
        when(referenceMapper.countLocation(anyLong())).thenReturn(1);
    }

    private SealUpsertRequest createRequest() {
        SealUpsertRequest request = new SealUpsertRequest();
        request.setSealName("公司公章");
        request.setSealType("company");
        request.setCustodianEmployeeId(100L);
        request.setLocationId(200L);
        request.setRemark("行政保管");
        return request;
    }

    private Seal seal(long id, String status) {
        Seal seal = new Seal();
        seal.setId(id);
        seal.setSealCode("ADM-SEAL-000001");
        seal.setSealName("公司公章");
        seal.setSealType("COMPANY");
        seal.setSealStatus(status);
        seal.setCustodianEmployeeId(100L);
        return seal;
    }

    @Test
    void create_leavesCodeToSystemAndStoresOnlyCustodianId() {
        when(txService.create(any(Seal.class), isNull(), eq(operator), eq("k"), anyString())).thenReturn(10L);
        String result = service.create(createRequest(), "k");
        assertEquals("10", result);
        ArgumentCaptor<Seal> captor = ArgumentCaptor.forClass(Seal.class);
        verify(txService).create(captor.capture(), isNull(), eq(operator), eq("k"), anyString());
        Seal saved = captor.getValue();
        assertNull(saved.getSealCode());
        assertNull(saved.getSealStatus());
        assertEquals("公司公章", saved.getSealName());
        assertEquals("COMPANY", saved.getSealType());
        assertEquals(100L, saved.getCustodianEmployeeId());
        assertEquals(200L, saved.getLocationId());
        assertEquals("行政保管", saved.getRemark());
    }

    @Test
    void create_rejectsManualSealCode() {
        SealUpsertRequest request = createRequest();
        request.setSealCode("SEAL-HAND-001");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("印章编码由系统自动生成"));
        verify(txService, never()).create(any(), any(), any(), any(), any());
    }

    @Test
    void create_validatesRequiredFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));
        SealUpsertRequest noName = createRequest();
        noName.setSealName(" ");
        ServiceException exName = assertThrows(ServiceException.class, () -> service.create(noName, "k"));
        assertTrue(exName.getMessage().contains("印章名称不能为空"));
        SealUpsertRequest badType = createRequest();
        badType.setSealType("STAMP");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("不支持的印章类型"));
        SealUpsertRequest noCustodian = createRequest();
        noCustodian.setCustodianEmployeeId(null);
        ServiceException exCustodian = assertThrows(ServiceException.class, () -> service.create(noCustodian, "k"));
        assertTrue(exCustodian.getMessage().contains("保管人员工ID不能为空"));
        when(referenceMapper.countEmployee(100L)).thenReturn(0);
        ServiceException exMissingEmp = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exMissingEmp.getMessage().contains("保管人员工不存在"));
        when(referenceMapper.countEmployee(100L)).thenReturn(1);
        when(referenceMapper.countLocation(200L)).thenReturn(0);
        ServiceException exLocation = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exLocation.getMessage().contains("保管地点不存在或已停用"));
    }

    @Test
    void create_acceptsOptionalLocationAndUploadImage() {
        SealUpsertRequest request = createRequest();
        request.setLocationId(null);
        request.setImageFileId(300L);
        when(txService.create(any(Seal.class), eq(300L), eq(operator), eq("k"), anyString())).thenReturn(11L);
        assertEquals("11", service.create(request, "k"));
        verify(fileSupport).requireUploadFile(300L);
    }

    @Test
    void update_rejectsManualCodeAndChecksRelationConsistency() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.update(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));
        SealUpsertRequest manualCode = createRequest();
        manualCode.setId(10L);
        manualCode.setSealCode("ADM-SEAL-000002");
        ServiceException exCode = assertThrows(ServiceException.class, () -> service.update(manualCode, "k"));
        assertTrue(exCode.getMessage().contains("印章编码由系统自动生成"));
        SealUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少印章档案ID"));

        Seal existing = seal(10L, SealConstants.STATUS_ACTIVE);
        existing.setImageFileRelationId(500L);
        when(txService.selectById(10L)).thenReturn(existing);
        SealUpsertRequest stale = createRequest();
        stale.setId(10L);
        stale.setImageFileRelationId(501L);
        ServiceException exStale = assertThrows(ServiceException.class, () -> service.update(stale, "k"));
        assertTrue(exStale.getMessage().contains("印章图片关系已变化"));
    }

    @Test
    void update_succeedsWithoutChangingCode() {
        SealUpsertRequest request = createRequest();
        request.setId(10L);
        request.setSealName("公司公章（新）");
        request.setImageFileRelationId(500L);
        Seal current = seal(10L, SealConstants.STATUS_ACTIVE);
        current.setImageFileRelationId(500L);
        when(txService.selectById(10L)).thenReturn(current);
        service.update(request, "k");
        ArgumentCaptor<Seal> captor = ArgumentCaptor.forClass(Seal.class);
        verify(txService).update(eq(current), captor.capture(), isNull(), eq(500L), eq(operator), eq("k"), anyString());
        Seal patch = captor.getValue();
        assertNull(patch.getSealCode());
        assertEquals("公司公章（新）", patch.getSealName());
    }

    @Test
    void changeStatus_allowsValidTransitionsAndRecordsReason() {
        when(txService.selectById(10L)).thenReturn(seal(10L, SealConstants.STATUS_ACTIVE));
        SealStatusRequest request = new SealStatusRequest();
        request.setTargetStatus("disabled");
        request.setReason("临时停用");
        service.changeStatus(10L, request, "k");
        verify(txService).transition(eq(10L), eq(SealConstants.STATUS_ACTIVE), eq(SealConstants.STATUS_DISABLED),
                eq("临时停用"), eq(operator), eq("k"), anyString());

        when(txService.selectById(11L)).thenReturn(seal(11L, SealConstants.STATUS_DISABLED));
        SealStatusRequest reactivate = new SealStatusRequest();
        reactivate.setTargetStatus("ACTIVE");
        service.changeStatus(11L, reactivate, "k");
        verify(txService).transition(eq(11L), eq(SealConstants.STATUS_DISABLED), eq(SealConstants.STATUS_ACTIVE),
                isNull(), eq(operator), eq("k"), anyString());

        when(txService.selectById(12L)).thenReturn(seal(12L, SealConstants.STATUS_LOST));
        SealStatusRequest revoke = new SealStatusRequest();
        revoke.setTargetStatus("REVOKED");
        service.changeStatus(12L, revoke, "k");
        verify(txService).transition(eq(12L), eq(SealConstants.STATUS_LOST), eq(SealConstants.STATUS_REVOKED),
                isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_rejectsSameIllegalAndUnknownTargets() {
        when(txService.selectById(10L)).thenReturn(seal(10L, SealConstants.STATUS_ACTIVE));
        when(txService.selectById(12L)).thenReturn(seal(12L, SealConstants.STATUS_LOST));
        when(txService.selectById(13L)).thenReturn(seal(13L, SealConstants.STATUS_REVOKED));

        SealStatusRequest same = new SealStatusRequest();
        same.setTargetStatus("ACTIVE");
        ServiceException exSame = assertThrows(ServiceException.class,
                () -> service.changeStatus(10L, same, "k"));
        assertTrue(exSame.getMessage().contains("无需重复变更"));

        SealStatusRequest illegal = new SealStatusRequest();
        illegal.setTargetStatus("ACTIVE");
        ServiceException exLost = assertThrows(ServiceException.class,
                () -> service.changeStatus(12L, illegal, "k"));
        assertTrue(exLost.getMessage().contains("印章状态不能从 LOST 变更为 ACTIVE"));

        ServiceException exRevoked = assertThrows(ServiceException.class,
                () -> service.changeStatus(13L, same, "k"));
        assertTrue(exRevoked.getMessage().contains("印章状态不能从 REVOKED 变更为 ACTIVE"));

        SealStatusRequest blank = new SealStatusRequest();
        blank.setTargetStatus(" ");
        ServiceException exBlank = assertThrows(ServiceException.class,
                () -> service.changeStatus(10L, blank, "k"));
        assertTrue(exBlank.getMessage().contains("目标状态不能为空"));

        SealStatusRequest unknown = new SealStatusRequest();
        unknown.setTargetStatus("BROKEN");
        ServiceException exUnknown = assertThrows(ServiceException.class,
                () -> service.changeStatus(10L, unknown, "k"));
        assertTrue(exUnknown.getMessage().contains("不支持的印章状态"));
        verify(txService, never()).transition(anyLong(), anyString(), anyString(), any(), any(), anyString(), anyString());
    }

    @Test
    void detail_rejectsMissingSeal() {
        when(txService.selectById(99L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(99L));
        assertTrue(ex.getMessage().contains("印章档案不存在"));
    }

    @Test
    void history_readsBusinessStatusLogs() {
        when(txService.selectById(10L)).thenReturn(seal(10L, SealConstants.STATUS_ACTIVE));
        when(historyQueryMapper.selectByBusiness(SealConstants.BIZ_SEAL, 10L)).thenReturn(Collections.emptyList());
        List<SealHistoryVO> history = service.history(10L);
        assertTrue(history.isEmpty());
        verify(historyQueryMapper).selectByBusiness(SealConstants.BIZ_SEAL, 10L);
    }

    @Test
    void idempotentReplaySkipsCreate() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(5L);
        assertEquals("5", service.create(createRequest(), "k"));
        verify(txService, never()).create(any(), any(), any(), any(), any());
    }
}
