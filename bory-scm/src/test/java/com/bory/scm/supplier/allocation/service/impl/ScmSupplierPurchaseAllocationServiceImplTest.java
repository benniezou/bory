package com.bory.scm.supplier.allocation.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationItem;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicy;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicyVersion;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.AllocationItemInput;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.PolicyCreateRequest;
import com.bory.scm.supplier.allocation.mapper.ScmSupplierPurchaseAllocationItemMapper;
import com.bory.scm.supplier.allocation.mapper.ScmSupplierPurchaseAllocationPolicyMapper;
import com.bory.scm.supplier.allocation.mapper.ScmSupplierPurchaseAllocationPolicyVersionMapper;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyDetailVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualification;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationReceiveMapper;

class ScmSupplierPurchaseAllocationServiceImplTest
{
    private ScmSupplierPurchaseAllocationPolicyMapper policyMapper;
    private ScmSupplierPurchaseAllocationPolicyVersionMapper versionMapper;
    private ScmSupplierPurchaseAllocationItemMapper itemMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierSupplyQualificationMapper qualificationMapper;
    private ScmSupplierSupplyQualificationReceiveMapper receiveMapper;
    private ScmNumberService numberService;
    private ScmSupplierPurchaseAllocationServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierPurchaseAllocationPolicy.class);
        initTableInfo(ScmSupplierPurchaseAllocationPolicyVersion.class);
        initTableInfo(ScmSupplierPurchaseAllocationItem.class);
        policyMapper = mock(ScmSupplierPurchaseAllocationPolicyMapper.class);
        versionMapper = mock(ScmSupplierPurchaseAllocationPolicyVersionMapper.class);
        itemMapper = mock(ScmSupplierPurchaseAllocationItemMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        qualificationMapper = mock(ScmSupplierSupplyQualificationMapper.class);
        receiveMapper = mock(ScmSupplierSupplyQualificationReceiveMapper.class);
        numberService = mock(ScmNumberService.class);
        when(policyMapper.insert(any(ScmSupplierPurchaseAllocationPolicy.class))).thenReturn(1);
        when(policyMapper.updateById(any(ScmSupplierPurchaseAllocationPolicy.class))).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierPurchaseAllocationPolicyVersion.class))).thenReturn(1);
        when(versionMapper.updateById(any(ScmSupplierPurchaseAllocationPolicyVersion.class))).thenReturn(1);
        when(itemMapper.insert(any(ScmSupplierPurchaseAllocationItem.class))).thenReturn(1);
        when(itemMapper.updateById(any(ScmSupplierPurchaseAllocationItem.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY"), anyLong()))
                .thenReturn("SCM-PAP-202612-000001");
        ScmSupplier supplier10 = new ScmSupplier();
        supplier10.setId(10L);
        supplier10.setDeleted(0);
        ScmSupplier supplier20 = new ScmSupplier();
        supplier20.setId(20L);
        supplier20.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier10);
        when(supplierMapper.selectById(20L)).thenReturn(supplier20);
        service = new ScmSupplierPurchaseAllocationServiceImpl(policyMapper, versionMapper, itemMapper,
                supplierMapper, qualificationMapper, receiveMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static AllocationItemInput item(Long supplierId, Long materialId, String target,
            String min, String max)
    {
        return new AllocationItemInput("MATERIAL", supplierId, materialId, null, null, null, null, null,
                null, target == null ? null : new BigDecimal(target),
                min == null ? null : new BigDecimal(min), max == null ? null : new BigDecimal(max),
                null, null, 1);
    }

    private static AllocationItemInput qualifiedItem(Long supplierId, Long materialId, Long qualificationId,
            Long sourceId, Long sourceSiteId, Long receiveLocationId, String target)
    {
        return new AllocationItemInput("SUPPLIER_MATERIAL", supplierId, materialId, null, qualificationId,
                sourceId, sourceSiteId, receiveLocationId, null, new BigDecimal(target), null, null, null,
                null, 1);
    }

    private static ScmSupplierPurchaseAllocationPolicy policy(Long id, String method, String scope)
    {
        ScmSupplierPurchaseAllocationPolicy policy = new ScmSupplierPurchaseAllocationPolicy();
        policy.setId(id);
        policy.setPolicyCode("SCM-PAP-1");
        policy.setPolicyName("份额策略");
        policy.setAllocationScope(scope);
        policy.setAllocationMethod(method);
        policy.setAllocationStatus("DRAFT");
        policy.setEffectiveAt(LocalDateTime.of(2026, 12, 24, 0, 0));
        policy.setCreatedBy(1L);
        policy.setCreatedAt(LocalDateTime.now());
        return policy;
    }

    private static ScmSupplierPurchaseAllocationPolicyVersion version(Long id, Long policyId, int versionNo,
            String method, String scope, String status)
    {
        ScmSupplierPurchaseAllocationPolicyVersion version = new ScmSupplierPurchaseAllocationPolicyVersion();
        version.setId(id);
        version.setPolicyId(policyId);
        version.setVersionNo(versionNo);
        version.setAllocationMethod(method);
        version.setAllocationScope(scope);
        version.setAllocationSnapshot("{}");
        version.setSnapshotSchemaVersion("1");
        version.setSnapshotDigest("b".repeat(64));
        version.setVersionStatus(status);
        version.setCreatedAt(LocalDateTime.now());
        return version;
    }

    private static ScmSupplierPurchaseAllocationItem itemEntity(Long id, Long versionId, Long supplierId,
            Long materialId, String target, String min, String max)
    {
        ScmSupplierPurchaseAllocationItem item = new ScmSupplierPurchaseAllocationItem();
        item.setId(id);
        item.setPolicyVersionId(versionId);
        item.setScopeType("MATERIAL");
        item.setSupplierId(supplierId);
        item.setMaterialId(materialId);
        item.setScopeKey("MATERIAL:" + materialId);
        item.setTargetPercentage(target == null ? null : new BigDecimal(target));
        item.setMinimumPercentage(min == null ? null : new BigDecimal(min));
        item.setMaximumPercentage(max == null ? null : new BigDecimal(max));
        item.setPriority(1);
        item.setItemStatus("DRAFT");
        item.setCreatedAt(LocalDateTime.now());
        return item;
    }

    @Test
    void createPolicyPersistsDraftVersionSnapshotAndNormalizedItems()
    {
        PolicyCreateRequest request = new PolicyCreateRequest("物料份额策略", "MATERIAL", "PERCENTAGE",
                LocalDateTime.of(2026, 12, 24, 0, 0), null, "默认份额", List.of(
                        item(10L, 100L, "60", "50", "70"),
                        item(20L, 100L, "40", "30", "50")));

        PolicyDetailVO result = service.createPolicy(request, 9L);

        ArgumentCaptor<ScmSupplierPurchaseAllocationPolicy> policyCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseAllocationPolicy.class);
        verify(policyMapper).insert(policyCap.capture());
        ScmSupplierPurchaseAllocationPolicy policy = policyCap.getValue();
        assertNotNull(policy.getId());
        assertEquals("SCM-PAP-202612-000001", policy.getPolicyCode());
        assertEquals("DRAFT", policy.getAllocationStatus());
        assertEquals("PERCENTAGE", policy.getAllocationMethod());
        assertEquals("MATERIAL", policy.getAllocationScope());
        assertNull(policy.getCurrentVersionId());
        assertEquals(9L, policy.getCreatedBy());
        assertNotNull(policy.getCreatedAt());

        ArgumentCaptor<ScmSupplierPurchaseAllocationPolicyVersion> versionCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseAllocationPolicyVersion.class);
        verify(versionMapper).insert(versionCap.capture());
        ScmSupplierPurchaseAllocationPolicyVersion version = versionCap.getValue();
        assertEquals(policy.getId(), version.getPolicyId());
        assertEquals(1, version.getVersionNo());
        assertEquals("DRAFT", version.getVersionStatus());
        assertNotNull(version.getAllocationSnapshot());
        assertEquals(64, version.getSnapshotDigest().length());
        assertEquals("1", version.getSnapshotSchemaVersion());

        ArgumentCaptor<ScmSupplierPurchaseAllocationItem> itemCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseAllocationItem.class);
        verify(itemMapper, times(2)).insert(itemCap.capture());
        ScmSupplierPurchaseAllocationItem first = itemCap.getAllValues().get(0);
        assertEquals(version.getId(), first.getPolicyVersionId());
        assertEquals("MATERIAL", first.getScopeType());
        assertEquals("MATERIAL:100", first.getScopeKey());
        assertEquals("DRAFT", first.getItemStatus());
        assertEquals(0, new BigDecimal("60").compareTo(first.getTargetPercentage()));
        assertNotNull(first.getCreatedAt());
        assertEquals(1, result.version().versionNo());
        assertEquals(2, result.currentItems().size());

        PolicyCreateRequest duplicate = new PolicyCreateRequest("重复份额", "MATERIAL", "PERCENTAGE",
                LocalDateTime.now(), null, null, List.of(
                        item(10L, 100L, "50", null, null),
                        item(10L, 100L, "50", null, null)));
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.createPolicy(duplicate, 9L));
        assertEquals("同一份额策略版本内供应商范围不能重复：10/MATERIAL:100", error.getMessage());

        PolicyCreateRequest invalidMethod = new PolicyCreateRequest("非法方法", "MATERIAL", "RATIO",
                LocalDateTime.now(), null, null, List.of(item(10L, 100L, "100", null, null)));
        ServiceException methodError = assertThrows(ServiceException.class,
                () -> service.createPolicy(invalidMethod, 9L));
        assertEquals("份额分配方式取值不合法：RATIO", methodError.getMessage());
    }

    @Test
    void publishPolicyVersionValidatesPercentageMethodAndPublishesAtomically()
    {
        ScmSupplierPurchaseAllocationPolicy policy = policy(50L, "PERCENTAGE", "MATERIAL");
        ScmSupplierPurchaseAllocationPolicyVersion version = version(60L, 50L, 1, "PERCENTAGE", "MATERIAL",
                "DRAFT");
        when(policyMapper.selectByIdForUpdate(50L)).thenReturn(policy);
        when(versionMapper.selectByIdForUpdate(60L)).thenReturn(version);
        when(itemMapper.selectByVersionId(60L)).thenReturn(List.of(
                itemEntity(701L, 60L, 10L, 100L, "60", "50", "70"),
                itemEntity(702L, 60L, 20L, 100L, "30", "20", "50")));
        ServiceException sumError = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("百分比份额目标合计必须等于100%", sumError.getMessage());

        when(itemMapper.selectByVersionId(60L)).thenReturn(List.of(
                itemEntity(701L, 60L, 10L, 100L, "60", "50", "70"),
                itemEntity(702L, 60L, 20L, 100L, "40", "30", "50")));
        ScmSupplierPurchaseAllocationItem mixed = itemEntity(703L, 60L, 30L, 100L, "0", null, null);
        mixed.setTargetQuantity(new BigDecimal("50"));
        when(itemMapper.selectByVersionId(60L)).thenReturn(List.of(
                itemEntity(701L, 60L, 10L, 100L, "100", "90", "100"), mixed));
        ServiceException mixingError = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("百分比模式不能混用数量或金额份额", mixingError.getMessage());

        ScmSupplierPurchaseAllocationPolicyVersion old = version(59L, 50L, 1, "PERCENTAGE", "MATERIAL",
                "ACTIVE");
        when(itemMapper.selectByVersionId(60L)).thenReturn(List.of(
                itemEntity(701L, 60L, 10L, 100L, "60", "50", "70"),
                itemEntity(702L, 60L, 20L, 100L, "40", "30", "50")));
        when(versionMapper.selectActiveByPolicyIdForUpdate(50L)).thenReturn(List.of(old));

        PolicyDetailVO published = service.publishPolicyVersion(50L, 60L, 9L);

        assertEquals("ACTIVE", version.getVersionStatus());
        assertEquals(9L, version.getApprovedBy());
        assertNotNull(version.getApprovedAt());
        assertNotNull(version.getEffectiveAt());
        assertEquals("SUPERSEDED", old.getVersionStatus());
        verify(versionMapper).updateById(old);
        verify(versionMapper).updateById(version);
        assertEquals("ACTIVE", policy.getAllocationStatus());
        assertEquals(60L, policy.getCurrentVersionId());
        verify(policyMapper).updateById(policy);
        ArgumentCaptor<ScmSupplierPurchaseAllocationItem> itemCap = ArgumentCaptor.forClass(
                ScmSupplierPurchaseAllocationItem.class);
        verify(itemMapper, times(2)).updateById(itemCap.capture());
        assertEquals("ACTIVE", itemCap.getAllValues().get(0).getItemStatus());
        assertEquals("ACTIVE", published.currentItems().get(0).itemStatus());

        ServiceException republish = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("仅草稿状态的采购份额策略版本允许发布", republish.getMessage());
    }

    @Test
    void publishValidatesQualificationWindowSourceSiteAndReceiveLocation()
    {
        ScmSupplierPurchaseAllocationPolicy policy = policy(50L, "PERCENTAGE", "SUPPLIER_MATERIAL");
        ScmSupplierPurchaseAllocationPolicyVersion version = version(60L, 50L, 1, "PERCENTAGE",
                "SUPPLIER_MATERIAL", "DRAFT");
        ScmSupplierPurchaseAllocationItem item = new ScmSupplierPurchaseAllocationItem();
        item.setId(701L);
        item.setPolicyVersionId(60L);
        item.setScopeType("SUPPLIER_MATERIAL");
        item.setSupplierId(10L);
        item.setMaterialId(100L);
        item.setSupplyQualificationId(700L);
        item.setSourceId(200L);
        item.setSourceSiteId(300L);
        item.setReceiveLocationId(400L);
        item.setScopeKey("SUPPLIER_MATERIAL:100:700");
        item.setTargetPercentage(new BigDecimal("100"));
        item.setItemStatus("DRAFT");
        when(policyMapper.selectByIdForUpdate(50L)).thenReturn(policy);
        when(versionMapper.selectByIdForUpdate(60L)).thenReturn(version);
        when(itemMapper.selectByVersionId(60L)).thenReturn(List.of(item));

        ScmSupplierSupplyQualification qualification = new ScmSupplierSupplyQualification();
        qualification.setId(700L);
        qualification.setSupplierId(10L);
        qualification.setMaterialId(100L);
        qualification.setSourceId(200L);
        qualification.setSourceSiteId(300L);
        qualification.setReceiveScopeType("SPECIFIED");
        qualification.setQualificationStatus("APPROVED");
        qualification.setExpireAt(LocalDateTime.of(2026, 12, 30, 0, 0));
        when(qualificationMapper.selectById(700L)).thenReturn(qualification);
        when(receiveMapper.selectCurrentByQualificationId(700L)).thenReturn(List.of());

        ServiceException locationError = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("接收地点不在供货资格有效范围内", locationError.getMessage());

        qualification.setQualificationStatus("SUSPENDED");
        ServiceException statusError = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("份额明细引用的供货资格未处于有效状态", statusError.getMessage());

        qualification.setQualificationStatus("APPROVED");
        qualification.setSupplierId(20L);
        ServiceException supplierError = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("份额明细供应商与供货资格供应商不一致", supplierError.getMessage());

        qualification.setSupplierId(10L);
        qualification.setSourceSiteId(301L);
        ServiceException sourceError = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("生产来源或生产地点与供货资格不一致", sourceError.getMessage());

        qualification.setSourceSiteId(300L);
        qualification.setExpireAt(LocalDateTime.of(2020, 1, 1, 0, 0));
        ServiceException expiredError = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("份额明细引用的供货资格已过期", expiredError.getMessage());
    }

    @Test
    void publishValidatesQuantityAndAmountFields()
    {
        ScmSupplierPurchaseAllocationPolicy policy = policy(50L, "QUANTITY", "MATERIAL");
        ScmSupplierPurchaseAllocationPolicyVersion version = version(60L, 50L, 1, "QUANTITY", "MATERIAL",
                "DRAFT");
        ScmSupplierPurchaseAllocationItem mixed = itemEntity(701L, 60L, 10L, 100L, "100", null, null);
        when(policyMapper.selectByIdForUpdate(50L)).thenReturn(policy);
        when(versionMapper.selectByIdForUpdate(60L)).thenReturn(version);
        when(itemMapper.selectByVersionId(60L)).thenReturn(List.of(mixed));
        ServiceException quantityMix = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("数量模式不能混用百分比字段", quantityMix.getMessage());

        mixed.setTargetPercentage(null);
        ServiceException missingQuantity = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("数量模式必须填写大于0的目标数量", missingQuantity.getMessage());

        policy.setAllocationMethod("AMOUNT");
        version.setAllocationMethod("AMOUNT");
        mixed.setTargetQuantity(new BigDecimal("10"));
        ServiceException amountMix = assertThrows(ServiceException.class,
                () -> service.publishPolicyVersion(50L, 60L, 9L));
        assertEquals("金额模式不能混用百分比或数量字段", amountMix.getMessage());

        mixed.setTargetQuantity(null);
        ScmSupplierPurchaseAllocationPolicyVersion old = version(59L, 50L, 1, "AMOUNT", "MATERIAL",
                "ACTIVE");
        when(versionMapper.selectActiveByPolicyIdForUpdate(50L)).thenReturn(List.of(old));
        mixed.setTargetAmount(new BigDecimal("1000"));
        PolicyDetailVO result = service.publishPolicyVersion(50L, 60L, 9L);
        assertEquals("ACTIVE", version.getVersionStatus());
        assertEquals("ACTIVE", mixed.getItemStatus());
        assertEquals("ACTIVE", result.policy().allocationStatus());
    }
}
