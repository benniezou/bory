package com.bory.scm.supplier.strategy.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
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
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategy;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyScope;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyVersion;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.ScopeInput;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyCreateRequest;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyResolveRequest;
import com.bory.scm.supplier.strategy.mapper.ScmSupplierPurchaseStrategyMapper;
import com.bory.scm.supplier.strategy.mapper.ScmSupplierPurchaseStrategyScopeMapper;
import com.bory.scm.supplier.strategy.mapper.ScmSupplierPurchaseStrategyVersionMapper;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.ResolvedStrategyVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyDetailVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyVersionVO;

class ScmSupplierPurchaseStrategyServiceImplTest
{
    private ScmSupplierPurchaseStrategyMapper strategyMapper;
    private ScmSupplierPurchaseStrategyVersionMapper versionMapper;
    private ScmSupplierPurchaseStrategyScopeMapper scopeMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmNumberService numberService;
    private ScmSupplierPurchaseStrategyServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierPurchaseStrategy.class);
        initTableInfo(ScmSupplierPurchaseStrategyVersion.class);
        initTableInfo(ScmSupplierPurchaseStrategyScope.class);
        strategyMapper = mock(ScmSupplierPurchaseStrategyMapper.class);
        versionMapper = mock(ScmSupplierPurchaseStrategyVersionMapper.class);
        scopeMapper = mock(ScmSupplierPurchaseStrategyScopeMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        numberService = mock(ScmNumberService.class);
        when(strategyMapper.insert(any(ScmSupplierPurchaseStrategy.class))).thenReturn(1);
        when(strategyMapper.updateById(any(ScmSupplierPurchaseStrategy.class))).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierPurchaseStrategyVersion.class))).thenReturn(1);
        when(versionMapper.updateById(any(ScmSupplierPurchaseStrategyVersion.class))).thenReturn(1);
        when(scopeMapper.insert(any(ScmSupplierPurchaseStrategyScope.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_PURCHASE_STRATEGY"), anyLong()))
                .thenReturn("SCM-PS-202612-000001");
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        service = new ScmSupplierPurchaseStrategyServiceImpl(strategyMapper, versionMapper, scopeMapper,
                supplierMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScopeInput materialScope(Long materialId, String mode, Integer priority)
    {
        return new ScopeInput("MATERIAL", null, materialId, null, null, null, null, null, mode, priority);
    }

    private static ScopeInput supplierScope(Long supplierId, String mode, Integer priority)
    {
        return new ScopeInput("SUPPLIER", supplierId, null, null, null, null, null, null, mode, priority);
    }

    private static ScopeInput allScope(String mode, Integer priority)
    {
        return new ScopeInput("ALL", null, null, null, null, null, null, null, mode, priority);
    }

    private static ScmSupplierPurchaseStrategy strategy(Long id, String code, String type, Integer priority,
            Long supplierId, Long currentVersionId)
    {
        ScmSupplierPurchaseStrategy strategy = new ScmSupplierPurchaseStrategy();
        strategy.setId(id);
        strategy.setStrategyCode(code);
        strategy.setStrategyName(code + "策略");
        strategy.setSupplierId(supplierId);
        strategy.setStrategyType(type);
        strategy.setStrategyStatus(currentVersionId == null ? "DRAFT" : "ACTIVE");
        strategy.setCurrentVersionId(currentVersionId);
        strategy.setPriority(priority);
        strategy.setCreatedBy(1L);
        strategy.setCreatedAt(LocalDateTime.now());
        return strategy;
    }

    private static ScmSupplierPurchaseStrategyVersion version(Long id, Long strategyId, int versionNo,
            String type, Integer priority, String status)
    {
        ScmSupplierPurchaseStrategyVersion version = new ScmSupplierPurchaseStrategyVersion();
        version.setId(id);
        version.setStrategyId(strategyId);
        version.setVersionNo(versionNo);
        version.setStrategyType(type);
        version.setPriority(priority);
        version.setStrategySnapshot("{}");
        version.setSnapshotSchemaVersion("1");
        version.setSnapshotDigest("a".repeat(64));
        version.setVersionStatus(status);
        version.setCreatedBy(1L);
        version.setCreatedAt(LocalDateTime.now());
        return version;
    }

    private static ScmSupplierPurchaseStrategyScope scope(Long versionId, String targetType, Long targetId,
            Long materialId, String mode, Integer priority)
    {
        ScmSupplierPurchaseStrategyScope scope = new ScmSupplierPurchaseStrategyScope();
        scope.setId((long) (Math.random() * 100000));
        scope.setStrategyId(50L);
        scope.setStrategyVersionId(versionId);
        scope.setTargetType(targetType);
        scope.setTargetId(targetId);
        scope.setMaterialId(materialId);
        scope.setScopeMode(mode);
        scope.setPriority(priority);
        return scope;
    }

    @Test
    void createStrategyPersistsDraftVersionSnapshotAndRejectsConflictingScopes()
    {
        StrategyCreateRequest request = new StrategyCreateRequest("限制采购策略", 10L, "RESTRICTED", 50,
                "限制物料采购", LocalDateTime.of(2026, 12, 24, 0, 0), null, List.of(
                        supplierScope(10L, "INCLUDE", 5), materialScope(100L, "INCLUDE", 6)));

        StrategyDetailVO result = service.createStrategy(request, 9L);

        ArgumentCaptor<ScmSupplierPurchaseStrategy> strategyCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseStrategy.class);
        verify(strategyMapper).insert(strategyCap.capture());
        ScmSupplierPurchaseStrategy strategy = strategyCap.getValue();
        assertNotNull(strategy.getId());
        assertEquals("SCM-PS-202612-000001", strategy.getStrategyCode());
        assertEquals("RESTRICTED", strategy.getStrategyType());
        assertEquals("DRAFT", strategy.getStrategyStatus());
        assertNull(strategy.getCurrentVersionId());
        assertEquals(50, strategy.getPriority());
        assertEquals(9L, strategy.getCreatedBy());
        assertNotNull(strategy.getCreatedAt());

        ArgumentCaptor<ScmSupplierPurchaseStrategyVersion> versionCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseStrategyVersion.class);
        verify(versionMapper).insert(versionCap.capture());
        ScmSupplierPurchaseStrategyVersion version = versionCap.getValue();
        assertEquals(strategy.getId(), version.getStrategyId());
        assertEquals(1, version.getVersionNo());
        assertEquals("DRAFT", version.getVersionStatus());
        assertNotNull(version.getStrategySnapshot());
        assertEquals(64, version.getSnapshotDigest().length());
        assertEquals("1", version.getSnapshotSchemaVersion());

        ArgumentCaptor<ScmSupplierPurchaseStrategyScope> scopeCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseStrategyScope.class);
        verify(scopeMapper, times(2)).insert(scopeCap.capture());
        ScmSupplierPurchaseStrategyScope first = scopeCap.getAllValues().get(0);
        assertEquals(version.getId(), first.getStrategyVersionId());
        assertEquals(strategy.getId(), first.getStrategyId());
        assertEquals("SUPPLIER:10", first.getScopeKey());
        assertEquals("INCLUDE", first.getScopeMode());
        assertEquals("MATERIAL:100", scopeCap.getAllValues().get(1).getScopeKey());
        assertEquals(1, result.version().versionNo());
        assertEquals(2, result.scopes().size());

        StrategyCreateRequest conflict = new StrategyCreateRequest("冲突策略", 10L, "RESTRICTED", 50,
                null, LocalDateTime.now(), null, List.of(
                        materialScope(100L, "INCLUDE", 1), materialScope(100L, "EXCLUDE", 2)));
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.createStrategy(conflict, 9L));
        assertEquals("同一策略版本内范围不能重复或相互冲突：MATERIAL:100", error.getMessage());

        StrategyCreateRequest invalidType = new StrategyCreateRequest("非法策略", 10L, "UNKNOWN", 50,
                null, LocalDateTime.now(), null, List.of(allScope("INCLUDE", 1)));
        ServiceException typeError = assertThrows(ServiceException.class,
                () -> service.createStrategy(invalidType, 9L));
        assertEquals("采购策略类型取值不合法：UNKNOWN", typeError.getMessage());
    }

    @Test
    void publishStrategyVersionSupersedesPreviousActiveAndUpdatesCurrentPointer()
    {
        ScmSupplierPurchaseStrategy strategy = strategy(50L, "SCM-PS-1", "RESTRICTED", 50, 10L, null);
        strategy.setStrategyStatus("ACTIVE");
        ScmSupplierPurchaseStrategyVersion version = version(60L, 50L, 2, "RESTRICTED", 50, "DRAFT");
        ScmSupplierPurchaseStrategyVersion old = version(59L, 50L, 1, "RESTRICTED", 40, "ACTIVE");
        when(versionMapper.selectByIdForUpdate(60L)).thenReturn(version);
        when(strategyMapper.selectByIdForUpdate(50L)).thenReturn(strategy);
        when(versionMapper.selectActiveByStrategyIdForUpdate(50L)).thenReturn(List.of(old));
        when(scopeMapper.selectByVersionId(60L)).thenReturn(List.of(
                scope(60L, "ALL", null, null, "INCLUDE", 1)));

        StrategyVersionVO result = service.publishStrategyVersion(60L, 9L);

        assertEquals("ACTIVE", version.getVersionStatus());
        assertEquals(9L, version.getApprovedBy());
        assertNotNull(version.getApprovedAt());
        assertNotNull(version.getEffectiveAt());
        assertEquals("SUPERSEDED", old.getVersionStatus());
        verify(versionMapper).updateById(old);
        verify(versionMapper).updateById(version);
        assertEquals("ACTIVE", strategy.getStrategyStatus());
        assertEquals(60L, strategy.getCurrentVersionId());
        assertEquals("RESTRICTED", strategy.getStrategyType());
        assertEquals(50, strategy.getPriority());
        assertNotNull(strategy.getUpdatedAt());
        verify(strategyMapper).updateById(strategy);
        assertEquals("ACTIVE", result.versionStatus());

        ServiceException error = assertThrows(ServiceException.class,
                () -> service.publishStrategyVersion(60L, 9L));
        assertEquals("仅草稿状态的采购策略版本允许发布", error.getMessage());
    }

    @Test
    void resolveStrategyUsesSpecificityScopePriorityStrategyPriorityAndExcludes()
    {
        ScmSupplierPurchaseStrategy s1 = strategy(1L, "SCM-PS-1", "MONITORED", 100, 10L, 11L);
        ScmSupplierPurchaseStrategy s2 = strategy(2L, "SCM-PS-2", "RESTRICTED", 80, 10L, 12L);
        ScmSupplierPurchaseStrategy s3 = strategy(3L, "SCM-PS-3", "PREFERRED", 200, 10L, 13L);
        ScmSupplierPurchaseStrategy s4 = strategy(4L, "SCM-PS-4", "PREFERRED", 300, 10L, 14L);
        when(strategyMapper.selectActiveForResolve()).thenReturn(List.of(s1, s2, s3, s4));
        when(versionMapper.selectById(11L)).thenReturn(version(11L, 1L, 1, "MONITORED", 100, "ACTIVE"));
        when(versionMapper.selectById(12L)).thenReturn(version(12L, 2L, 1, "RESTRICTED", 80, "ACTIVE"));
        when(versionMapper.selectById(13L)).thenReturn(version(13L, 3L, 1, "PREFERRED", 200, "ACTIVE"));
        when(versionMapper.selectById(14L)).thenReturn(version(14L, 4L, 1, "PREFERRED", 300, "ACTIVE"));
        when(scopeMapper.selectByVersionId(11L)).thenReturn(List.of(
                scope(11L, "SUPPLIER", 10L, null, "INCLUDE", 5)));
        when(scopeMapper.selectByVersionId(12L)).thenReturn(List.of(
                scope(12L, "MATERIAL", null, 100L, "INCLUDE", 5)));
        when(scopeMapper.selectByVersionId(13L)).thenReturn(List.of(
                scope(13L, "SUPPLIER", 10L, null, "INCLUDE", 9)));
        when(scopeMapper.selectByVersionId(14L)).thenReturn(List.of(
                scope(14L, "SUPPLIER", 10L, null, "INCLUDE", 9),
                scope(14L, "MATERIAL", null, 100L, "EXCLUDE", 1)));

        ResolvedStrategyVO bySpecificity = service.resolveStrategy(new StrategyResolveRequest(10L, 100L,
                null, null, null, null, "PUR"));
        assertTrue(bySpecificity.matched());
        assertEquals(2L, bySpecificity.strategyId());
        assertEquals(12L, bySpecificity.versionId());
        assertEquals("RESTRICTED", bySpecificity.strategyType());
        assertEquals("MATERIAL", bySpecificity.matchedScopeType());

        ResolvedStrategyVO byScopePriority = service.resolveStrategy(new StrategyResolveRequest(10L, 200L,
                null, null, null, null, "PUR"));
        assertTrue(byScopePriority.matched());
        assertEquals(4L, byScopePriority.strategyId());
        assertEquals("PREFERRED", byScopePriority.strategyType());
        assertEquals("SUPPLIER", byScopePriority.matchedScopeType());

        ResolvedStrategyVO notMatched = service.resolveStrategy(new StrategyResolveRequest(99L, 100L,
                null, null, null, null, "PUR"));
        assertFalse(notMatched.matched());
        assertEquals("NORMAL", notMatched.strategyType());
        assertNull(notMatched.strategyId());

        ResolvedStrategyVO excludedButOther = service.resolveStrategy(new StrategyResolveRequest(10L, 300L,
                null, null, null, null, "PUR"));
        assertEquals(4L, excludedButOther.strategyId());
        assertEquals("PREFERRED", excludedButOther.strategyType());
    }
}
