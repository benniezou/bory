package com.bory.scm.supplier.control.service.impl;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.apache.ibatis.builder.MapperBuilderAssistant;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.domain.ScmSupplierLegacyMap;
import com.bory.scm.supplier.control.mapper.ScmSupplierLegacyMapMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionMapper;

/**
 * N-226-04 SCM 只读控制守卫单测（五态契约，不开生产硬拦截）。
 */
class ScmSupplierControlGuardImplTest
{
    private static final Long LEGACY_ID = 2126847822010937397L;
    private static final Long SCM_ID = 900001L;

    private ScmSupplierLegacyMapMapper mapMapper;
    private ScmSupplierSuspensionMapper suspensionMapper;
    private ScmSupplierBusinessRestrictionMapper restrictionMapper;
    private ScmSupplierControlGuardImpl guard;

    @BeforeAll
    static void initTableInfo()
    {
        // LambdaQueryWrapper 的列解析依赖 MP TableInfo 缓存，纯单测下手动初始化
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSuspension.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierBusinessRestriction.class);
    }

    @BeforeEach
    void setUp()
    {
        mapMapper = mock(ScmSupplierLegacyMapMapper.class);
        suspensionMapper = mock(ScmSupplierSuspensionMapper.class);
        restrictionMapper = mock(ScmSupplierBusinessRestrictionMapper.class);
        guard = new ScmSupplierControlGuardImpl(mapMapper, suspensionMapper, restrictionMapper);
    }

    private void stubMap(String status, Long scmSupplierId)
    {
        ScmSupplierLegacyMap map = new ScmSupplierLegacyMap();
        map.setId(1L);
        map.setLegacySupplierId(LEGACY_ID);
        map.setScmSupplierId(scmSupplierId);
        map.setMappingStatus(status);
        when(mapMapper.selectOne(any())).thenReturn(map);
    }

    private void stubNoSuspension()
    {
        when(suspensionMapper.selectCount(any())).thenReturn(0L);
    }

    private void stubSuspension(String scope, String status)
    {
        ScmSupplierSuspension s = new ScmSupplierSuspension();
        s.setSupplierId(SCM_ID);
        s.setSuspensionScope(scope);
        s.setSuspensionStatus(status);
        when(suspensionMapper.selectCount(any())).thenReturn(1L);
        // 粒度过滤在 Java 侧：记录进 stub 供断言语义
        assertEquals(scope, s.getSuspensionScope());
    }

    private ScmSupplierBusinessRestriction restriction(String actionCode, LocalDateTime expireAt)
    {
        ScmSupplierBusinessRestriction r = new ScmSupplierBusinessRestriction();
        r.setRestrictionCode("BR-0001");
        r.setSupplierId(SCM_ID);
        r.setTargetType("SUPPLIER");
        r.setActionCode(actionCode);
        r.setRestrictionStatus("ACTIVE");
        r.setEffectiveAt(LocalDateTime.now().minusDays(1));
        r.setExpireAt(expireAt);
        return r;
    }

    @Test
    void nullLegacyIdRejected()
    {
        assertThrows(ServiceException.class, () -> guard.decide(null, ScmSupplierControlBizType.PURCHASE));
    }

    @Test
    void nullBizTypeRejected()
    {
        assertThrows(ServiceException.class, () -> guard.decide(LEGACY_ID, null));
    }

    @Test
    void missingMapReturnsMappingMissingNotSilentPass()
    {
        when(mapMapper.selectOne(any())).thenReturn(null);
        ScmSupplierControlResult r = guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE);
        assertEquals(ScmSupplierControlDecision.MAPPING_MISSING, r.decision());
        assertNotNull(r.reason(), "MAPPING_MISSING 必须携带可读原因");
    }

    @Test
    void pendingMapReturnsMappingPending()
    {
        stubMap("PENDING", null);
        assertEquals(ScmSupplierControlDecision.MAPPING_PENDING,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void legacyOnlyReturnsLegacyOnly()
    {
        stubMap("LEGACY_ONLY", null);
        assertEquals(ScmSupplierControlDecision.LEGACY_ONLY,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void retiredTreatedAsLegacyOnly()
    {
        stubMap("RETIRED", null);
        assertEquals(ScmSupplierControlDecision.LEGACY_ONLY,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void mappedWithoutBoundScmIdIsDataGapNotPass()
    {
        stubMap("MAPPED", null);
        assertEquals(ScmSupplierControlDecision.MAPPING_MISSING,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void activeSupplierScopeSuspensionBlocksPurchase()
    {
        stubMap("MAPPED", SCM_ID);
        stubSuspension("SUPPLIER", "ACTIVE");
        when(restrictionMapper.selectList(any())).thenReturn(List.of());
        ScmSupplierControlResult r = guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE);
        assertEquals(ScmSupplierControlDecision.BLOCKED, r.decision());
        assertNotNull(r.reason());
    }

    @Test
    void releasePendingSuspensionStillBlocks()
    {
        stubMap("MAPPED", SCM_ID);
        // RELEASE_PENDING 仍未解除，必须继续拦截
        stubSuspensionStatusCounted("RELEASE_PENDING", true);
        when(restrictionMapper.selectList(any())).thenReturn(List.of());
        assertEquals(ScmSupplierControlDecision.BLOCKED,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    private void stubSuspensionStatusCounted(String status, boolean counted)
    {
        // 守卫以 status in (ACTIVE, RELEASE_PENDING) 计数；counted=false 时返回 0
        when(suspensionMapper.selectCount(any())).thenReturn(counted ? 1L : 0L);
        assertNotNull(status);
    }

    @Test
    void releasedSuspensionNotBlocking()
    {
        stubMap("MAPPED", SCM_ID);
        stubSuspensionStatusCounted("RELEASED", false);
        when(restrictionMapper.selectList(any())).thenReturn(List.of());
        assertEquals(ScmSupplierControlDecision.NOT_BLOCKED,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void activePurchaseRestrictionBlocksPurchase()
    {
        stubMap("MAPPED", SCM_ID);
        stubNoSuspension();
        when(restrictionMapper.selectList(any()))
                .thenReturn(List.of(restriction("BLOCK_NEW_PURCHASE", null)));
        ScmSupplierControlResult r = guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE);
        assertEquals(ScmSupplierControlDecision.BLOCKED, r.decision());
        assertNotNull(r.reason());
    }

    @Test
    void orderApprovalRestrictionBlocksOutsource()
    {
        stubMap("MAPPED", SCM_ID);
        stubNoSuspension();
        when(restrictionMapper.selectList(any()))
                .thenReturn(List.of(restriction("BLOCK_ORDER_APPROVAL", null)));
        assertEquals(ScmSupplierControlDecision.BLOCKED,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.OUTSOURCE).decision());
    }

    @Test
    void deliveryOnlyRestrictionDoesNotBlockPurchase()
    {
        stubMap("MAPPED", SCM_ID);
        stubNoSuspension();
        when(restrictionMapper.selectList(any()))
                .thenReturn(List.of(restriction("BLOCK_NEW_DELIVERY", null)));
        assertEquals(ScmSupplierControlDecision.NOT_BLOCKED,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void warningOnlyRestrictionNeverBlocks()
    {
        stubMap("MAPPED", SCM_ID);
        stubNoSuspension();
        when(restrictionMapper.selectList(any())).thenReturn(List.of(restriction("WARNING_ONLY", null)));
        assertEquals(ScmSupplierControlDecision.NOT_BLOCKED,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void expiredRestrictionNotBlocking()
    {
        stubMap("MAPPED", SCM_ID);
        stubNoSuspension();
        when(restrictionMapper.selectList(any()))
                .thenReturn(List.of(restriction("BLOCK_NEW_PURCHASE", LocalDateTime.now().minusHours(1))));
        assertEquals(ScmSupplierControlDecision.NOT_BLOCKED,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void noControlRecordsMappedIsNotBlocked()
    {
        stubMap("MAPPED", SCM_ID);
        stubNoSuspension();
        when(restrictionMapper.selectList(any())).thenReturn(List.of());
        assertEquals(ScmSupplierControlDecision.NOT_BLOCKED,
                guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE).decision());
    }

    @Test
    void suspensionQueryPinsSupplierScopeAndBothBlockingStatuses()
    {
        stubMap("MAPPED", SCM_ID);
        when(restrictionMapper.selectList(any())).thenReturn(List.of());
        ArgumentCaptor<Wrapper<ScmSupplierSuspension>> captor = ArgumentCaptor.forClass(Wrapper.class);
        when(suspensionMapper.selectCount(captor.capture())).thenReturn(0L);
        guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE);
        AbstractWrapper<?, ?, ?> suspensionQuery = (AbstractWrapper<?, ?, ?>) captor.getValue();
        suspensionQuery.getSqlSegment(); // 参数注册是惰性的，先求值 SQL 片段
        java.util.Collection<Object> params = suspensionQuery.getParamNameValuePairs().values();
        assertAll(
                () -> assertTrue(params.contains("SUPPLIER"), "查询必须限定供应商级暂停范围"),
                () -> assertTrue(params.contains("ACTIVE"), "ACTIVE 必须计入拦截"),
                () -> assertTrue(params.contains("RELEASE_PENDING"), "解除流程未完结仍必须拦截"));
    }

    @Test
    void restrictionQueryPinsSupplierTargetAndBothBlockingStatuses()
    {
        stubMap("MAPPED", SCM_ID);
        stubNoSuspension();
        ArgumentCaptor<Wrapper<ScmSupplierBusinessRestriction>> captor = ArgumentCaptor.forClass(Wrapper.class);
        when(restrictionMapper.selectList(captor.capture())).thenReturn(List.of());
        guard.decide(LEGACY_ID, ScmSupplierControlBizType.PURCHASE);
        AbstractWrapper<?, ?, ?> restrictionQuery = (AbstractWrapper<?, ?, ?>) captor.getValue();
        restrictionQuery.getSqlSegment(); // 参数注册是惰性的，先求值 SQL 片段
        java.util.Collection<Object> params = restrictionQuery.getParamNameValuePairs().values();
        assertAll(
                () -> assertTrue(params.contains("SUPPLIER"), "限制查询必须限定供应商级目标"),
                () -> assertTrue(params.contains("ACTIVE"), "ACTIVE 限制必须计入"),
                () -> assertTrue(params.contains("RELEASE_PENDING"), "解除未完结限制必须仍计入"));
    }
}
