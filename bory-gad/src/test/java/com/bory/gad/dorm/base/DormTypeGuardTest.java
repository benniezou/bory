package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.dto.DormTypeQuery;
import com.bory.gad.dorm.base.dto.DormTypeStatusRequest;
import com.bory.gad.dorm.base.dto.DormTypeUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import com.bory.gad.dorm.base.service.impl.DormTypeServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormTypeTxService;
import com.bory.gad.dorm.base.vo.DormTypeVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 宿舍类型档案守卫：编码用户录入且公司内唯一、枚举/容量/排序校验、ACTIVE↔INACTIVE 流转、公司隔离与幂等重放。 */
class DormTypeGuardTest extends DormBaseGuardTestBase {

    private static final String BIZ = DormBaseConstants.BIZ_TYPE;

    private DormTypeTxService txService;

    private DormTypeMapper typeMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormTypeServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(DormTypeTxService.class);
        typeMapper = mock(DormTypeMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new DormTypeServiceImpl(txService, typeMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private DormTypeUpsertRequest createRequest() {
        DormTypeUpsertRequest request = new DormTypeUpsertRequest();
        request.setCompanyId(1L);
        request.setTypeCode(" D-01 ");
        request.setTypeName(" 四人间 ");
        request.setTypeDescription("标准四人间");
        request.setDefaultCapacity(4);
        request.setApplicableEmployeeType("REGULAR");
        return request;
    }

    private DormType type(long id, long companyId, String status) {
        DormType type = new DormType();
        type.setId(id);
        type.setCompanyId(companyId);
        type.setTypeCode("D-01");
        type.setTypeName("四人间");
        type.setGenderPolicy(DormBaseConstants.GENDER_UNRESTRICTED);
        type.setDefaultCapacity(4);
        type.setStatus(status);
        type.setSortOrder(0);
        type.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        type.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0, 0));
        return type;
    }

    @Test
    void create_normalizesFieldsForcesActiveDefaultSortAndWritesToTx() {
        DormTypeUpsertRequest request = createRequest();
        DormTypeUpsertRequest missingCompany = createRequest();
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(missingCompany, "k")).getMessage());
        when(txService.create(any(DormType.class), anyString(), eq(operator), eq("k"), anyString()))
                .thenReturn(66L);

        String result = service.create(request, "k");

        assertEquals("66", result);
        ArgumentCaptor<DormType> typeCaptor = ArgumentCaptor.forClass(DormType.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(typeCaptor.capture(), reasonCaptor.capture(), eq(operator), eq("k"),
                anyString());
        DormType saved = typeCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("D-01", saved.getTypeCode());
        assertEquals("四人间", saved.getTypeName());
        assertEquals(DormBaseConstants.GENDER_UNRESTRICTED, saved.getGenderPolicy());
        assertEquals(4, saved.getDefaultCapacity());
        assertEquals(0, saved.getSortOrder());
        assertEquals(DormBaseConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals(DormBaseConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(idempotencyGuard).findReplayResult(eq(BIZ), eq("k"), anyString());
    }

    @Test
    void create_rejectsMissingFieldsInvalidEnumsAndBadNumbers() {
        DormTypeUpsertRequest blankCode = createRequest();
        blankCode.setTypeCode(" ");
        assertEquals("宿舍类型编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        DormTypeUpsertRequest blankName = createRequest();
        blankName.setTypeName("");
        assertEquals("宿舍类型名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        DormTypeUpsertRequest badGender = createRequest();
        badGender.setGenderPolicy("OTHER");
        assertEquals("性别策略不正确：OTHER", assertThrows(ServiceException.class,
                () -> service.create(badGender, "k")).getMessage());

        DormTypeUpsertRequest zeroCapacity = createRequest();
        zeroCapacity.setDefaultCapacity(0);
        assertEquals("默认容纳人数必须大于等于 1", assertThrows(ServiceException.class,
                () -> service.create(zeroCapacity, "k")).getMessage());

        DormTypeUpsertRequest negativeSort = createRequest();
        negativeSort.setSortOrder(-1);
        assertEquals("排序号不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeSort, "k")).getMessage());

        DormTypeUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        verify(txService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_duplicateCodeInCompanyRejected() {
        when(typeMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("宿舍类型编码已存在", ex.getMessage());
        verify(txService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_idempotentReplayReturnsExistingIdBeforeUniquenessCheck() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        String result = service.create(createRequest(), "k");
        assertEquals("88", result);
        verify(typeMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_missingIdempotencyKeyRejected() {
        when(idempotencyGuard.requireKey("missing"))
                .thenThrow(new ServiceException("缺少幂等键（Idempotency-Key），请重新打开页面后提交"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "missing"));
        assertTrue(ex.getMessage().contains("缺少幂等键"));
        verify(txService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_checksUniqueExcludingSelfAndPassesPatch() {
        DormType current = type(10L, 1L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.selectById(10L)).thenReturn(current);
        when(typeMapper.selectCount(any())).thenReturn(0L);
        DormTypeUpsertRequest request = createRequest();
        request.setId(10L);
        request.setTypeCode("D-02");
        request.setSortOrder(5);

        service.update(request, "k");

        ArgumentCaptor<DormType> patchCaptor = ArgumentCaptor.forClass(DormType.class);
        verify(txService).update(eq(current), patchCaptor.capture(),
                eq(DormBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"), anyString());
        assertEquals("D-02", patchCaptor.getValue().getTypeCode());
        assertEquals(5, patchCaptor.getValue().getSortOrder());
        verify(typeMapper).selectCount(any());
    }

    @Test
    void update_crossCompanyOrDuplicateRejected() {
        DormType otherCompany = type(10L, 2L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.selectById(10L)).thenReturn(otherCompany);
        DormTypeUpsertRequest request = createRequest();
        request.setId(10L);
        assertEquals("宿舍类型不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        DormType current = type(11L, 1L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.selectById(11L)).thenReturn(current);
        when(typeMapper.selectCount(any())).thenReturn(1L);
        request.setId(11L);
        assertEquals("宿舍类型编码已存在", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_allowsActiveInactiveAndRejectsSameOrInvalid() {
        DormType current = type(10L, 1L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.selectById(10L)).thenReturn(current);
        DormTypeStatusRequest request = new DormTypeStatusRequest();
        request.setTargetStatus("inactive");
        request.setReason("停用类型");

        service.changeStatus(1L, 10L, request, "k");

        verify(txService).transition(eq(current), eq(DormBaseConstants.STATUS_INACTIVE), eq("停用类型"),
                eq(operator), eq("k"), anyString());
        verify(idempotencyGuard).requireKey("k");
    }

    @Test
    void changeStatus_rejectsSameTargetInvalidEnumAndReplaySkips() {
        DormType current = type(10L, 1L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.selectById(10L)).thenReturn(current);
        DormTypeStatusRequest same = new DormTypeStatusRequest();
        same.setTargetStatus("ACTIVE");
        assertEquals("宿舍类型状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, same, "k")).getMessage());

        DormTypeStatusRequest invalid = new DormTypeStatusRequest();
        invalid.setTargetStatus("CLOSED");
        assertEquals("目标状态不正确：CLOSED", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, invalid, "k")).getMessage());

        DormTypeStatusRequest valid = new DormTypeStatusRequest();
        valid.setStatus("INACTIVE");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(10L);
        service.changeStatus(1L, 10L, valid, "k");
        verify(txService, never()).transition(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void changeStatus_defaultReasonAndMissingRequest() {
        DormType current = type(10L, 1L, DormBaseConstants.STATUS_INACTIVE);
        when(typeMapper.selectById(10L)).thenReturn(current);
        DormTypeStatusRequest request = new DormTypeStatusRequest();
        request.setStatus("active");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq(DormBaseConstants.STATUS_ACTIVE),
                eq(DormBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, null, "k")).getMessage());
    }

    @Test
    void detail_isolatesByCompanyAndFormatsVo() {
        DormType current = type(10L, 1L, DormBaseConstants.STATUS_ACTIVE);
        when(typeMapper.selectById(10L)).thenReturn(current);
        DormTypeVO vo = service.detail(1L, 10L);
        assertEquals("10", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());
        assertEquals("宿舍类型不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(2L, 10L)).getMessage());
        when(typeMapper.selectById(99L)).thenReturn(null);
        assertEquals("宿舍类型不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 99L)).getMessage());
    }

    @Test
    void page_requiresCompanyAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormTypeQuery missingCompany = new DormTypeQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());
        DormTypeQuery query = new DormTypeQuery();
        query.setCompanyId(1L);
        query.setStatus("active");
        query.setGenderPolicy("female");
        query.setKeyword("D-01");
        Page<DormType> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(type(10L, 1L, DormBaseConstants.STATUS_ACTIVE)));
        when(typeMapper.selectPage(any(Page.class), any())).thenReturn(source);
        var result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertNotNull(result.getRecords().get(0));
        assertEquals("10", result.getRecords().get(0).getId());
    }
}
