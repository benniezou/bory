package com.bory.gad.vehicle.operation;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleEnergyConstants;
import com.bory.gad.vehicle.operation.domain.VehicleEnergyRecord;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyQuery;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleEnergyRecordMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleEnergyServiceImpl;
import com.bory.gad.vehicle.operation.service.impl.VehicleEnergyTxService;
import com.bory.gad.vehicle.operation.vo.VehicleEnergyRecordVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆能源补给记录编排：默认 CONFIRMED、可建草稿、外部交易流水号防重、金额数量校验、
 * 仅 DRAFT 可改/可确认、仅 CONFIRMED 可冲销、详情/分页与幂等重放。
 */
class VehicleEnergyGuardTest extends VehicleOperationGuardTestBase {

    private VehicleEnergyTxService txService;

    private VehicleEnergyRecordMapper energyMapper;

    private VehicleMapper vehicleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private VehicleEnergyServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(VehicleEnergyTxService.class);
        energyMapper = mock(VehicleEnergyRecordMapper.class);
        vehicleMapper = mock(VehicleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new VehicleEnergyServiceImpl(txService, energyMapper, vehicleMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(VehicleEnergyConstants.NUMBER_ENERGY, null)).thenReturn("GAD-VEN-000001");
        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "NORMAL"));
        when(energyMapper.selectCount(any())).thenReturn(0L);
    }

    private Vehicle vehicle(long companyId, String status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(501L);
        vehicle.setCompanyId(companyId);
        vehicle.setVehicleStatus(status);
        vehicle.setDelFlag("0");
        return vehicle;
    }

    private VehicleEnergyUpsertRequest createRequest() {
        VehicleEnergyUpsertRequest request = new VehicleEnergyUpsertRequest();
        request.setCompanyId(1L);
        request.setSiteId(10L);
        request.setVehicleId(501L);
        request.setEnergyType("diesel");
        request.setSupplyAt(LocalDateTime.of(2026, 12, 20, 9, 0, 0));
        request.setSupplierId(901L);
        request.setSupplierName(" 中石化 ");
        request.setQuantity(new BigDecimal("40"));
        request.setUnitCode(" L ");
        request.setUnitPrice(new BigDecimal("7.5"));
        request.setTotalAmount(new BigDecimal("300"));
        request.setCurrencyCode("CNY");
        request.setMileageReading(new BigDecimal("1200"));
        request.setOperatingHours(new BigDecimal("60"));
        request.setEnergyCardNo(" CARD-1 ");
        request.setRemark(" 加满 ");
        return request;
    }

    private VehicleEnergyRecord record(long id, String status) {
        VehicleEnergyRecord record = new VehicleEnergyRecord();
        record.setId(id);
        record.setCompanyId(1L);
        record.setSiteId(10L);
        record.setVehicleId(501L);
        record.setEnergyRecordNo("GAD-VEN-000001");
        record.setEnergyType(VehicleEnergyConstants.ENERGY_DIESEL);
        record.setSupplyAt(LocalDateTime.of(2026, 12, 20, 9, 0, 0));
        record.setSupplierId(901L);
        record.setSupplierName("中石化");
        record.setQuantity(new BigDecimal("40"));
        record.setUnitCode("L");
        record.setUnitPrice(new BigDecimal("7.5"));
        record.setTotalAmount(new BigDecimal("300"));
        record.setCurrencyCode("CNY");
        record.setMileageReading(new BigDecimal("1200"));
        record.setOperatingHours(new BigDecimal("60"));
        record.setEnergyCardNo("CARD-1");
        record.setSourceType(VehicleEnergyConstants.SOURCE_MANUAL);
        record.setRecordStatus(status);
        record.setRemark("加满");
        record.setRecordedBy(100L);
        record.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 0, 5));
        return record;
    }

    @Test
    void create_generatesNumberAndDefaultsConfirmed() {
        when(txService.create(any(VehicleEnergyRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(60L);

        String result = service.create(createRequest(), "k");

        assertEquals("60", result);
        ArgumentCaptor<VehicleEnergyRecord> captor = ArgumentCaptor.forClass(VehicleEnergyRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleEnergyRecord saved = captor.getValue();
        assertEquals(VehicleEnergyConstants.STATUS_CONFIRMED, saved.getRecordStatus());
        assertEquals(VehicleEnergyConstants.ENERGY_DIESEL, saved.getEnergyType());
        assertEquals(VehicleEnergyConstants.SOURCE_MANUAL, saved.getSourceType());
        assertEquals("GAD-VEN-000001", saved.getEnergyRecordNo());
        assertEquals(2L, saved.getRecordedBy());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getSiteId());
        assertEquals(501L, saved.getVehicleId());
        assertEquals(901L, saved.getSupplierId());
        assertEquals("中石化", saved.getSupplierName());
        assertEquals(0, new BigDecimal("40").compareTo(saved.getQuantity()));
        assertEquals("L", saved.getUnitCode());
        assertEquals(0, new BigDecimal("7.5").compareTo(saved.getUnitPrice()));
        assertEquals(0, new BigDecimal("300").compareTo(saved.getTotalAmount()));
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(0, new BigDecimal("1200").compareTo(saved.getMileageReading()));
        assertEquals(0, new BigDecimal("60").compareTo(saved.getOperatingHours()));
        assertEquals("CARD-1", saved.getEnergyCardNo());
        assertEquals("加满", saved.getRemark());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(energyMapper, never()).selectCount(any());
    }

    @Test
    void create_supportsDraftAndRejectsInvalidStatus() {
        when(txService.create(any(VehicleEnergyRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(61L);
        VehicleEnergyUpsertRequest draft = createRequest();
        draft.setRecordStatus("draft");

        String result = service.create(draft, "k");

        assertEquals("61", result);
        ArgumentCaptor<VehicleEnergyRecord> captor = ArgumentCaptor.forClass(VehicleEnergyRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(VehicleEnergyConstants.STATUS_DRAFT, captor.getValue().getRecordStatus());

        VehicleEnergyUpsertRequest reversed = createRequest();
        reversed.setRecordStatus("REVERSED");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(reversed, "k"));
        assertTrue(ex.getMessage().contains("记录状态不正确，仅支持 DRAFT/CONFIRMED"));
    }

    @Test
    void create_allowsNullOptionalFields() {
        when(txService.create(any(VehicleEnergyRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(62L);
        VehicleEnergyUpsertRequest request = createRequest();
        request.setSupplierId(null);
        request.setSupplierName(" ");
        request.setUnitCode(null);
        request.setUnitPrice(null);
        request.setMileageReading(null);
        request.setOperatingHours(null);
        request.setEnergyCardNo("");
        request.setRemark(" ");

        String result = service.create(request, "k");

        assertEquals("62", result);
        ArgumentCaptor<VehicleEnergyRecord> captor = ArgumentCaptor.forClass(VehicleEnergyRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        VehicleEnergyRecord saved = captor.getValue();
        assertNull(saved.getSupplierId());
        assertNull(saved.getSupplierName());
        assertNull(saved.getUnitCode());
        assertNull(saved.getUnitPrice());
        assertNull(saved.getMileageReading());
        assertNull(saved.getOperatingHours());
        assertNull(saved.getEnergyCardNo());
        assertNull(saved.getRemark());
    }

    @Test
    void create_replaysIdempotentResultWithoutGeneratingNumber() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(88L);

        String result = service.create(createRequest(), "k");

        assertEquals("88", result);
        verify(txService, never()).create(any(VehicleEnergyRecord.class), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(vehicleMapper, never()).selectById(any());
    }

    @Test
    void create_validatesBasicRequiredFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        VehicleEnergyUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.create(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleEnergyUpsertRequest noSite = createRequest();
        noSite.setSiteId(null);
        ServiceException exSite = assertThrows(ServiceException.class, () -> service.create(noSite, "k"));
        assertTrue(exSite.getMessage().contains("站点ID不能为空"));

        VehicleEnergyUpsertRequest noVehicle = createRequest();
        noVehicle.setVehicleId(null);
        ServiceException exVehicle = assertThrows(ServiceException.class, () -> service.create(noVehicle, "k"));
        assertTrue(exVehicle.getMessage().contains("车辆ID不能为空"));

        VehicleEnergyUpsertRequest noTime = createRequest();
        noTime.setSupplyAt(null);
        ServiceException exTime = assertThrows(ServiceException.class, () -> service.create(noTime, "k"));
        assertTrue(exTime.getMessage().contains("加油/充电时间不能为空"));

        VehicleEnergyUpsertRequest noQuantity = createRequest();
        noQuantity.setQuantity(null);
        ServiceException exQuantity = assertThrows(ServiceException.class, () -> service.create(noQuantity, "k"));
        assertTrue(exQuantity.getMessage().contains("补给数量必须大于 0"));

        VehicleEnergyUpsertRequest noAmount = createRequest();
        noAmount.setTotalAmount(null);
        ServiceException exAmount = assertThrows(ServiceException.class, () -> service.create(noAmount, "k"));
        assertTrue(exAmount.getMessage().contains("总金额不能为空"));

        VehicleEnergyUpsertRequest noCurrency = createRequest();
        noCurrency.setCurrencyCode(" ");
        ServiceException exCurrency = assertThrows(ServiceException.class, () -> service.create(noCurrency, "k"));
        assertTrue(exCurrency.getMessage().contains("币种不能为空"));
        verify(txService, never()).create(any(VehicleEnergyRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_validatesQuantityAmountEnumsAndNegatives() {
        VehicleEnergyUpsertRequest zeroQuantity = createRequest();
        zeroQuantity.setQuantity(BigDecimal.ZERO);
        ServiceException exZero = assertThrows(ServiceException.class, () -> service.create(zeroQuantity, "k"));
        assertTrue(exZero.getMessage().contains("补给数量必须大于 0"));

        VehicleEnergyUpsertRequest negAmount = createRequest();
        negAmount.setTotalAmount(new BigDecimal("-1"));
        ServiceException exNegAmount = assertThrows(ServiceException.class, () -> service.create(negAmount, "k"));
        assertTrue(exNegAmount.getMessage().contains("总金额不能为负数"));

        VehicleEnergyUpsertRequest blankType = createRequest();
        blankType.setEnergyType(" ");
        ServiceException exBlankType = assertThrows(ServiceException.class, () -> service.create(blankType, "k"));
        assertTrue(exBlankType.getMessage().contains("能源类型不能为空"));

        VehicleEnergyUpsertRequest badType = createRequest();
        badType.setEnergyType("STEAM");
        ServiceException exBadType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exBadType.getMessage().contains("能源类型不正确"));

        VehicleEnergyUpsertRequest badSource = createRequest();
        badSource.setSourceType("CARD2");
        ServiceException exBadSource = assertThrows(ServiceException.class, () -> service.create(badSource, "k"));
        assertTrue(exBadSource.getMessage().contains("来源类型不正确"));

        VehicleEnergyUpsertRequest negPrice = createRequest();
        negPrice.setUnitPrice(new BigDecimal("-1"));
        ServiceException exPrice = assertThrows(ServiceException.class, () -> service.create(negPrice, "k"));
        assertTrue(exPrice.getMessage().contains("单价不能为负数"));

        VehicleEnergyUpsertRequest negMileage = createRequest();
        negMileage.setMileageReading(new BigDecimal("-1"));
        ServiceException exMileage = assertThrows(ServiceException.class, () -> service.create(negMileage, "k"));
        assertTrue(exMileage.getMessage().contains("补给时累计里程不能为负数"));

        VehicleEnergyUpsertRequest negHours = createRequest();
        negHours.setOperatingHours(new BigDecimal("-1"));
        ServiceException exHours = assertThrows(ServiceException.class, () -> service.create(negHours, "k"));
        assertTrue(exHours.getMessage().contains("补给时累计运行小时不能为负数"));
        verify(txService, never()).create(any(VehicleEnergyRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsUnusableVehicle() {
        when(vehicleMapper.selectById(501L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exMissing.getMessage().contains("车辆不存在或已删除"));

        Vehicle deleted = vehicle(1L, "NORMAL");
        deleted.setDelFlag("2");
        when(vehicleMapper.selectById(501L)).thenReturn(deleted);
        ServiceException exDeleted = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exDeleted.getMessage().contains("车辆不存在或已删除"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(2L, "NORMAL"));
        ServiceException exForeign = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exForeign.getMessage().contains("车辆不存在或无权访问"));

        when(vehicleMapper.selectById(501L)).thenReturn(vehicle(1L, "SCRAPPED"));
        ServiceException exScrapped = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(exScrapped.getMessage().contains("车辆已报废，不能登记能源记录"));
        verify(txService, never()).create(any(VehicleEnergyRecord.class), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsDuplicateExternalTransactionNo() {
        VehicleEnergyUpsertRequest request = createRequest();
        request.setExternalTransactionNo(" TX-001 ");
        when(energyMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("外部交易流水号已存在"));
        verify(txService, never()).create(any(VehicleEnergyRecord.class), any(), anyString(), anyString());

        when(energyMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(VehicleEnergyRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(60L);
        String result = service.create(request, "k");
        assertEquals("60", result);
        ArgumentCaptor<VehicleEnergyRecord> captor = ArgumentCaptor.forClass(VehicleEnergyRecord.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals("TX-001", captor.getValue().getExternalTransactionNo());
    }

    @Test
    void update_onlyDraftAllowedAndPatchesFields() {
        VehicleEnergyUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少能源记录ID"));

        VehicleEnergyUpsertRequest missing = createRequest();
        missing.setId(404L);
        when(txService.selectInCompany(1L, 404L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.update(missing, "k"));
        assertTrue(exMissing.getMessage().contains("能源记录不存在或无权访问"));

        VehicleEnergyUpsertRequest request = createRequest();
        request.setId(60L);
        when(txService.selectInCompany(1L, 60L)).thenReturn(record(60L, VehicleEnergyConstants.STATUS_CONFIRMED));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(exStatus.getMessage().contains("仅草稿状态的能源记录可修改"));
        verify(txService, never()).updateDraft(any(), any(), any(), any(), anyString(), anyString());

        VehicleEnergyRecord draft = record(60L, VehicleEnergyConstants.STATUS_DRAFT);
        when(txService.selectInCompany(1L, 60L)).thenReturn(draft);

        service.update(request, "k");

        ArgumentCaptor<VehicleEnergyRecord> captor = ArgumentCaptor.forClass(VehicleEnergyRecord.class);
        verify(txService).updateDraft(eq(1L), eq(draft), captor.capture(), eq(operator), eq("k"), anyString());
        VehicleEnergyRecord patch = captor.getValue();
        assertEquals(60L, patch.getId());
        assertEquals(VehicleEnergyConstants.ENERGY_DIESEL, patch.getEnergyType());
        assertEquals(VehicleEnergyConstants.SOURCE_MANUAL, patch.getSourceType());
        assertEquals(10L, patch.getSiteId());
        assertEquals(501L, patch.getVehicleId());
        assertEquals(0, new BigDecimal("40").compareTo(patch.getQuantity()));
        assertEquals(0, new BigDecimal("300").compareTo(patch.getTotalAmount()));
        assertEquals("CNY", patch.getCurrencyCode());
    }

    @Test
    void confirm_requiresDraftAndTransitionsToConfirmed() {
        when(txService.selectInCompany(1L, 60L)).thenReturn(record(60L, VehicleEnergyConstants.STATUS_CONFIRMED));
        ServiceException exConfirmed = assertThrows(ServiceException.class, () -> service.confirm(1L, 60L, "k"));
        assertTrue(exConfirmed.getMessage().contains("仅草稿状态的能源记录可确认"));

        when(txService.selectInCompany(1L, 60L)).thenReturn(record(60L, VehicleEnergyConstants.STATUS_REVERSED));
        ServiceException exReversed = assertThrows(ServiceException.class, () -> service.confirm(1L, 60L, "k"));
        assertTrue(exReversed.getMessage().contains("仅草稿状态的能源记录可确认"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 60L)).thenReturn(record(60L, VehicleEnergyConstants.STATUS_DRAFT));

        service.confirm(1L, 60L, "k");

        ArgumentCaptor<VehicleEnergyRecord> captor = ArgumentCaptor.forClass(VehicleEnergyRecord.class);
        verify(txService).transition(eq(1L), eq(60L), eq(VehicleEnergyConstants.STATUS_DRAFT),
                captor.capture(), eq(VehicleEnergyConstants.ACTION_CONFIRM), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleEnergyConstants.STATUS_CONFIRMED, captor.getValue().getRecordStatus());
    }

    @Test
    void reverse_requiresConfirmedAndTransitionsToReversed() {
        when(txService.selectInCompany(1L, 60L)).thenReturn(record(60L, VehicleEnergyConstants.STATUS_DRAFT));
        ServiceException exDraft = assertThrows(ServiceException.class, () -> service.reverse(1L, 60L, "k"));
        assertTrue(exDraft.getMessage().contains("仅已确认的能源记录可冲销"));

        when(txService.selectInCompany(1L, 60L)).thenReturn(record(60L, VehicleEnergyConstants.STATUS_REVERSED));
        ServiceException exReversed = assertThrows(ServiceException.class, () -> service.reverse(1L, 60L, "k"));
        assertTrue(exReversed.getMessage().contains("仅已确认的能源记录可冲销"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        when(txService.selectInCompany(1L, 60L))
                .thenReturn(record(60L, VehicleEnergyConstants.STATUS_CONFIRMED));

        service.reverse(1L, 60L, "k");

        ArgumentCaptor<VehicleEnergyRecord> captor = ArgumentCaptor.forClass(VehicleEnergyRecord.class);
        verify(txService).transition(eq(1L), eq(60L), eq(VehicleEnergyConstants.STATUS_CONFIRMED),
                captor.capture(), eq(VehicleEnergyConstants.ACTION_REVERSE), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(VehicleEnergyConstants.STATUS_REVERSED, captor.getValue().getRecordStatus());
    }

    @Test
    void detail_mapsEnergyVO() {
        when(txService.selectInCompany(1L, 60L)).thenReturn(record(60L, VehicleEnergyConstants.STATUS_CONFIRMED));

        VehicleEnergyRecordVO vo = service.detail(1L, 60L);

        assertEquals("60", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getSiteId());
        assertEquals("501", vo.getVehicleId());
        assertEquals("GAD-VEN-000001", vo.getEnergyRecordNo());
        assertEquals(VehicleEnergyConstants.ENERGY_DIESEL, vo.getEnergyType());
        assertEquals("2026-12-20 09:00:00", vo.getSupplyAt());
        assertEquals("901", vo.getSupplierId());
        assertEquals("中石化", vo.getSupplierName());
        assertEquals("40", vo.getQuantity());
        assertEquals("L", vo.getUnitCode());
        assertEquals("7.5", vo.getUnitPrice());
        assertEquals("300", vo.getTotalAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("1200", vo.getMileageReading());
        assertEquals("60", vo.getOperatingHours());
        assertEquals("CARD-1", vo.getEnergyCardNo());
        assertEquals(VehicleEnergyConstants.SOURCE_MANUAL, vo.getSourceType());
        assertEquals(VehicleEnergyConstants.STATUS_CONFIRMED, vo.getRecordStatus());
        assertEquals("加满", vo.getRemark());
        assertEquals("100", vo.getRecordedBy());
        assertEquals("2026-12-20 09:00:05", vo.getCreatedAt());
    }

    @Test
    void page_mapsRecordsAndRequiresCompanyId() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        VehicleEnergyQuery noCompany = new VehicleEnergyQuery();
        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.page(noCompany));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        VehicleEnergyQuery query = new VehicleEnergyQuery();
        query.setCompanyId(1L);
        query.setKeyword("GAD-VEN");
        query.setPageSize(500L);
        Page<VehicleEnergyRecord> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(Collections.singletonList(
                record(60L, VehicleEnergyConstants.STATUS_CONFIRMED)));
        when(txService.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("60", result.getRecords().get(0).getId());
        assertEquals("GAD-VEN-000001", result.getRecords().get(0).getEnergyRecordNo());
    }

    @Test
    void actions_replayIdempotentlyWithoutSideEffects() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(5L);
        VehicleEnergyUpsertRequest request = createRequest();
        request.setId(60L);

        String created = service.create(request, "k");
        service.update(request, "k");
        service.confirm(1L, 60L, "k");
        service.reverse(1L, 60L, "k");

        assertEquals("5", created);
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());
        verify(txService, never()).updateDraft(any(), any(), any(), any(), anyString(), anyString());
    }
}
