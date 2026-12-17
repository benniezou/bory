package com.bory.gad.dorm.fee;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormFeeRule;
import com.bory.gad.dorm.fee.dto.DormFeeRuleQuery;
import com.bory.gad.dorm.fee.dto.DormFeeRuleStatusRequest;
import com.bory.gad.dorm.fee.dto.DormFeeRuleUpsertRequest;
import com.bory.gad.dorm.fee.mapper.DormFeeRuleMapper;
import com.bory.gad.dorm.fee.service.impl.DormFeeRuleServiceImpl;
import com.bory.gad.dorm.fee.service.impl.DormFeeRuleTxService;
import com.bory.gad.dorm.fee.vo.DormFeeRuleVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 宿舍收费标准守卫：枚举/金额/币种/生效区间校验、楼栋/房间类型/房间同公司一致性、
 * rule_code 同公司唯一且不可变、仅 DRAFT 可编辑、状态机（DRAFT→ACTIVE / ACTIVE→INACTIVE / INACTIVE→ACTIVE）
 * 与同状态拒绝、审计记入 GAD_DORM_FEE_RULE（不写业务历史）、幂等重放与 CAS 冲突。
 */
class DormFeeRuleGuardTest extends DormFeeGuardTestBase {

    private DormFeeRuleMapper ruleMapper;

    private DormBuildingMapper buildingMapper;

    private DormTypeMapper typeMapper;

    private DormRoomMapper roomMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormFeeRuleServiceImpl service;

    @BeforeEach
    void setUp() {
        ruleMapper = mock(DormFeeRuleMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        typeMapper = mock(DormTypeMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormFeeRuleTxService realTx = new DormFeeRuleTxService(ruleMapper, auditTrail, idempotencyGuard);
        service = new DormFeeRuleServiceImpl(realTx, ruleMapper, buildingMapper, typeMapper, roomMapper,
                idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(ruleMapper.insert(any(DormFeeRule.class))).thenAnswer(invocation -> {
            DormFeeRule entity = invocation.getArgument(0);
            entity.setId(1001L);
            return 1;
        });
        when(ruleMapper.update(isNull(), any())).thenReturn(1);
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(typeMapper.selectById(20L)).thenReturn(type(20L, 1L));
        when(roomMapper.selectById(30L)).thenReturn(room(30L, 1L, 10L, 20L));
    }

    private static DormFeeRule rule(long id, long companyId, String status) {
        DormFeeRule rule = new DormFeeRule();
        rule.setId(id);
        rule.setCompanyId(companyId);
        rule.setRuleCode("RENT-001");
        rule.setRuleName("标准租金");
        rule.setFeeType("RENT");
        rule.setBuildingId(10L);
        rule.setRoomTypeId(20L);
        rule.setRoomId(30L);
        rule.setChargeMethod("MONTHLY");
        rule.setUnitPrice(new BigDecimal("1200.00"));
        rule.setUnitCode("月");
        rule.setCurrencyCode("CNY");
        rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rule.setEffectiveTo(LocalDate.of(2026, 12, 31));
        rule.setStatus(status);
        rule.setRemark("备注");
        rule.setCreatedBy(7L);
        rule.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        rule.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        return rule;
    }

    private static DormFeeRuleUpsertRequest upsertRequest() {
        DormFeeRuleUpsertRequest request = new DormFeeRuleUpsertRequest();
        request.setCompanyId(1L);
        request.setRuleCode(" RENT-001 ");
        request.setRuleName(" 标准租金 ");
        request.setFeeType("rent");
        request.setBuildingId(10L);
        request.setRoomTypeId(20L);
        request.setRoomId(30L);
        request.setChargeMethod("monthly");
        request.setUnitPrice(new BigDecimal("1200"));
        request.setUnitCode(" 月 ");
        request.setCurrencyCode("cny");
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        request.setRemark(" 备注 ");
        return request;
    }

    private static DormFeeRuleStatusRequest statusRequest(Long companyId, String status, String reason) {
        DormFeeRuleStatusRequest request = new DormFeeRuleStatusRequest();
        request.setCompanyId(companyId);
        request.setStatus(status);
        request.setReason(reason);
        return request;
    }

    private static DormBuilding building(long id, long companyId) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        return building;
    }

    private static DormType type(long id, long companyId) {
        DormType type = new DormType();
        type.setId(id);
        type.setCompanyId(companyId);
        return type;
    }

    private static DormRoom room(long id, long companyId, Long buildingId, Long roomTypeId) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        room.setRoomTypeId(roomTypeId);
        return room;
    }

    @Test
    void create_normalizesFieldsInitialDraftAndWritesAudit() {
        String id = service.create(upsertRequest(), "k");
        assertEquals("1001", id);

        verify(companyScopeResolver, org.mockito.Mockito.atLeastOnce()).assertWritable(2L, 1L);
        ArgumentCaptor<DormFeeRule> captor = ArgumentCaptor.forClass(DormFeeRule.class);
        verify(ruleMapper).insert(captor.capture());
        DormFeeRule saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("RENT-001", saved.getRuleCode());
        assertEquals("标准租金", saved.getRuleName());
        assertEquals("RENT", saved.getFeeType());
        assertEquals(10L, saved.getBuildingId());
        assertEquals(20L, saved.getRoomTypeId());
        assertEquals(30L, saved.getRoomId());
        assertEquals("MONTHLY", saved.getChargeMethod());
        assertEquals(new BigDecimal("1200"), saved.getUnitPrice());
        assertEquals("月", saved.getUnitCode());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(LocalDate.of(2026, 1, 1), saved.getEffectiveFrom());
        assertEquals(LocalDate.of(2026, 12, 31), saved.getEffectiveTo());
        assertEquals("备注", saved.getRemark());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        verify(buildingMapper).selectById(10L);
        verify(typeMapper).selectById(20L);
        verify(roomMapper).selectById(30L);
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_FEE_RULE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq(DormFeeConstants.ACTION_CREATE),
                eq(operator), eq(DormFeeConstants.DEFAULT_RULE_CREATE_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_FEE_RULE), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    @Test
    void create_fieldValidationGuards() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        DormFeeRuleUpsertRequest noCompany = upsertRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        DormFeeRuleUpsertRequest blankCode = upsertRequest();
        blankCode.setRuleCode("  ");
        assertEquals("收费规则编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        DormFeeRuleUpsertRequest blankName = upsertRequest();
        blankName.setRuleName(null);
        assertEquals("收费规则名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        DormFeeRuleUpsertRequest badType = upsertRequest();
        badType.setFeeType("food");
        assertEquals("收费类型不正确：FOOD", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        DormFeeRuleUpsertRequest noType = upsertRequest();
        noType.setFeeType(" ");
        assertEquals("收费类型不能为空", assertThrows(ServiceException.class,
                () -> service.create(noType, "k")).getMessage());

        DormFeeRuleUpsertRequest badMethod = upsertRequest();
        badMethod.setChargeMethod("weekly");
        assertEquals("计费方式不正确：WEEKLY", assertThrows(ServiceException.class,
                () -> service.create(badMethod, "k")).getMessage());

        DormFeeRuleUpsertRequest noPrice = upsertRequest();
        noPrice.setUnitPrice(null);
        assertEquals("收费单价不能为空", assertThrows(ServiceException.class,
                () -> service.create(noPrice, "k")).getMessage());

        DormFeeRuleUpsertRequest negativePrice = upsertRequest();
        negativePrice.setUnitPrice(new BigDecimal("-0.01"));
        assertEquals("收费单价不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativePrice, "k")).getMessage());

        DormFeeRuleUpsertRequest noCurrency = upsertRequest();
        noCurrency.setCurrencyCode(" ");
        assertEquals("币种不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCurrency, "k")).getMessage());

        DormFeeRuleUpsertRequest noFrom = upsertRequest();
        noFrom.setEffectiveFrom(null);
        assertEquals("生效开始日期不能为空", assertThrows(ServiceException.class,
                () -> service.create(noFrom, "k")).getMessage());

        DormFeeRuleUpsertRequest badRange = upsertRequest();
        badRange.setEffectiveFrom(LocalDate.of(2026, 6, 1));
        badRange.setEffectiveTo(LocalDate.of(2026, 5, 31));
        assertEquals("生效结束日期不能早于生效开始日期", assertThrows(ServiceException.class,
                () -> service.create(badRange, "k")).getMessage());

        DormFeeRuleUpsertRequest zeroBuilding = upsertRequest();
        zeroBuilding.setBuildingId(0L);
        assertEquals("楼栋ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(zeroBuilding, "k")).getMessage());

        DormFeeRuleUpsertRequest zeroRoom = upsertRequest();
        zeroRoom.setRoomId(0L);
        assertEquals("房间ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(zeroRoom, "k")).getMessage());

        verify(ruleMapper, never()).insert(any(DormFeeRule.class));
    }

    @Test
    void create_referenceConsistencyAndUniquenessGuards() {
        when(ruleMapper.selectCount(any())).thenReturn(1L);
        assertEquals("收费规则编码已存在：RENT-001", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(ruleMapper.selectCount(any())).thenReturn(0L);

        when(buildingMapper.selectById(10L)).thenReturn(null);
        assertEquals("所属楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        assertEquals("所属楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));

        when(typeMapper.selectById(20L)).thenReturn(null);
        assertEquals("房间类型不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(typeMapper.selectById(20L)).thenReturn(type(20L, 2L));
        assertEquals("房间类型不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(typeMapper.selectById(20L)).thenReturn(type(20L, 1L));

        when(roomMapper.selectById(30L)).thenReturn(null);
        assertEquals("所属房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(roomMapper.selectById(30L)).thenReturn(room(30L, 2L, 10L, 20L));
        assertEquals("所属房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(roomMapper.selectById(30L)).thenReturn(room(30L, 1L, 99L, 20L));
        assertEquals("所属房间与所属楼栋不一致", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(roomMapper.selectById(30L)).thenReturn(room(30L, 1L, 10L, 88L));
        assertEquals("所属房间与房间类型不一致", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k")).getMessage());
        when(roomMapper.selectById(30L)).thenReturn(room(30L, 1L, 10L, 20L));

        DormFeeRuleUpsertRequest noRefs = upsertRequest();
        noRefs.setBuildingId(null);
        noRefs.setRoomTypeId(null);
        noRefs.setRoomId(null);
        assertEquals("1001", service.create(noRefs, "k"));

        doThrow(new ServiceException("无权在该公司下维护数据"))
                .when(companyScopeResolver).assertWritable(2L, 1L);
        DormFeeRuleUpsertRequest blocked = upsertRequest();
        blocked.setCompanyId(1L);
        assertEquals("无权在该公司下维护数据", assertThrows(ServiceException.class,
                () -> service.create(blocked, "k2")).getMessage());
    }

    @Test
    void create_replaySkipsInsert_andDuplicateKeyMaps() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        assertEquals("1001", service.create(upsertRequest(), "k"));
        verify(ruleMapper, never()).insert(any(DormFeeRule.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(ruleMapper.insert(any(DormFeeRule.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("收费规则编码已存在", assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k2")).getMessage());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void update_onlyDraftRuleCodeImmutableAndWritesAudit() {
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "DRAFT"));
        DormFeeRuleUpsertRequest request = upsertRequest();
        request.setRuleName(" 新租金 ");
        request.setFeeType("service");
        request.setChargeMethod("fixed");
        request.setUnitPrice(new BigDecimal("150.5"));
        request.setCurrencyCode("usd");
        request.setRemark(null);
        request.setEffectiveTo(null);

        service.update(1001L, request, "k");

        verify(ruleMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_FEE_RULE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq(DormFeeConstants.ACTION_UPDATE),
                eq(operator), eq(DormFeeConstants.DEFAULT_RULE_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_FEE_RULE), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        DormFeeRuleUpsertRequest codeChange = upsertRequest();
        codeChange.setRuleCode("RENT-002");
        assertEquals("收费规则编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(1001L, codeChange, "k2")).getMessage());

        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "ACTIVE"));
        assertEquals("仅草稿(DRAFT)状态的收费标准可修改，当前状态：ACTIVE",
                assertThrows(ServiceException.class, () -> service.update(1001L, upsertRequest(), "k2")).getMessage());
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "INACTIVE"));
        assertEquals("仅草稿(DRAFT)状态的收费标准可修改，当前状态：INACTIVE",
                assertThrows(ServiceException.class, () -> service.update(1001L, upsertRequest(), "k2")).getMessage());

        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 2L, "DRAFT"));
        assertEquals("收费标准不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(1001L, upsertRequest(), "k2")).getMessage());
    }

    @Test
    void update_uniquenessReplayAndCasConflict() {
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "DRAFT"));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        service.update(1001L, upsertRequest(), "k");
        verify(ruleMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(ruleMapper.selectCount(any())).thenReturn(1L);
        assertEquals("收费规则编码已存在：RENT-001", assertThrows(ServiceException.class,
                () -> service.update(1001L, upsertRequest(), "k2")).getMessage());
        when(ruleMapper.selectCount(any())).thenReturn(0L);

        when(ruleMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.update(1001L, upsertRequest(), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍收费标准已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void changeStatus_validTransitionsWriteAuditAndIdempotency() {
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "DRAFT"));
        service.changeStatus(1L, 1001L, statusRequest(null, "ACTIVE", null), "k");

        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "ACTIVE"));
        service.changeStatus(1L, 1001L, statusRequest(1L, "inactive", "停用"), "k");

        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "INACTIVE"));
        service.changeStatus(1L, 1001L, statusRequest(null, "active", null), "k2");

        verify(ruleMapper, times(3)).update(isNull(), any());
        ArgumentCaptor<String> fromCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> toCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail, times(3)).logStatus(eq(1L), eq(DormFeeConstants.BIZ_FEE_RULE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), fromCaptor.capture(), toCaptor.capture(),
                eq(DormFeeConstants.ACTION_STATUS_CHANGE), eq(operator), reasonCaptor.capture());
        assertEquals(List.of("DRAFT", "ACTIVE", "INACTIVE"), fromCaptor.getAllValues());
        assertEquals(List.of("ACTIVE", "INACTIVE", "ACTIVE"), toCaptor.getAllValues());
        assertEquals(List.of(DormFeeConstants.DEFAULT_RULE_STATUS_REASON, "停用",
                DormFeeConstants.DEFAULT_RULE_STATUS_REASON), reasonCaptor.getAllValues());
        verify(idempotencyGuard, times(3)).record(eq(DormFeeConstants.BIZ_FEE_RULE), anyString(),
                anyString(), eq(1001L), eq(1L), eq(2L));
        verify(companyScopeResolver, org.mockito.Mockito.atLeastOnce()).assertWritable(2L, 1L);
    }

    @Test
    void changeStatus_rejectsSameIllegalInvalidAndCrossCompany() {
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "DRAFT"));
        assertEquals("收费标准状态不正确：ON", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, "on", null), "k")).getMessage());
        assertEquals("收费标准状态不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, " ", null), "k")).getMessage());
        assertEquals("收费标准当前已处于 DRAFT 状态，无需重复操作", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, "DRAFT", null), "k")).getMessage());
        assertEquals("收费标准状态不允许从 DRAFT 变更为 INACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, "INACTIVE", null), "k")).getMessage());

        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "ACTIVE"));
        assertEquals("收费标准当前已处于 ACTIVE 状态，无需重复操作", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, "ACTIVE", null), "k")).getMessage());
        assertEquals("收费标准状态不允许从 ACTIVE 变更为 DRAFT", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, "DRAFT", null), "k")).getMessage());

        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(2L, "ACTIVE", null), "k")).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 1001L, statusRequest(null, "ACTIVE", null), "k")).getMessage());

        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 2L, "DRAFT"));
        assertEquals("收费标准不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, "ACTIVE", null), "k")).getMessage());

        verify(ruleMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void changeStatus_replayAndCasConflict() {
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "DRAFT"));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        service.changeStatus(1L, 1001L, statusRequest(null, "ACTIVE", null), "k");
        verify(ruleMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(ruleMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 1001L, statusRequest(null, "ACTIVE", null), "k"));
        assertTrue(conflict.getMessage().contains("宿舍收费标准已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void pageAndDetail_enforceCompanyAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());

        DormFeeRuleQuery missingCompany = new DormFeeRuleQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());

        DormFeeRuleQuery badType = new DormFeeRuleQuery();
        badType.setCompanyId(1L);
        badType.setFeeType("food");
        assertEquals("收费类型不正确：FOOD", assertThrows(ServiceException.class,
                () -> service.page(badType)).getMessage());

        DormFeeRuleQuery badStatus = new DormFeeRuleQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("x");
        assertEquals("收费标准状态不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        DormFeeRuleQuery badId = new DormFeeRuleQuery();
        badId.setCompanyId(1L);
        badId.setBuildingId(0L);
        assertEquals("楼栋ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badId)).getMessage());

        DormFeeRuleQuery query = new DormFeeRuleQuery();
        query.setCompanyId(1L);
        query.setFeeType("rent");
        query.setBuildingId(10L);
        query.setRoomTypeId(20L);
        query.setRoomId(30L);
        query.setStatus("draft");
        query.setEffectiveOn(LocalDate.of(2026, 6, 1));
        query.setKeyword(" 租金 ");
        Page<DormFeeRule> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(rule(1001L, 1L, "DRAFT")));
        when(ruleMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormFeeRuleVO row = result.getRecords().get(0);
        assertEquals("1001", row.getId());
        assertEquals("1", row.getCompanyId());
        assertEquals("RENT-001", row.getRuleCode());
        assertEquals("标准租金", row.getRuleName());
        assertEquals("RENT", row.getFeeType());
        assertEquals("10", row.getBuildingId());
        assertEquals("20", row.getRoomTypeId());
        assertEquals("30", row.getRoomId());
        assertEquals("MONTHLY", row.getChargeMethod());
        assertEquals("1200.00", row.getUnitPrice());
        assertEquals("月", row.getUnitCode());
        assertEquals("CNY", row.getCurrencyCode());
        assertEquals("2026-01-01", row.getEffectiveFrom());
        assertEquals("2026-12-31", row.getEffectiveTo());
        assertEquals("DRAFT", row.getStatus());
        assertEquals("备注", row.getRemark());
        assertEquals("7", row.getCreatedBy());
        assertEquals("2026-01-01 09:00:00", row.getCreatedAt());
        assertEquals("2026-01-02 09:00:00", row.getUpdatedAt());
        verify(ruleMapper).selectPage(any(), any());

        when(ruleMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        assertEquals("收费标准ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 2L, "DRAFT"));
        assertEquals("收费标准不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 1001L)).getMessage());
        when(ruleMapper.selectById(1001L)).thenReturn(rule(1001L, 1L, "DRAFT"));
        DormFeeRuleVO detail = service.detail(1L, 1001L);
        assertEquals("1001", detail.getId());
        assertEquals("RENT-001", detail.getRuleCode());
        assertEquals("1200.00", detail.getUnitPrice());
        assertEquals("DRAFT", detail.getStatus());
        assertEquals("2026-12-31", detail.getEffectiveTo());
    }
}
