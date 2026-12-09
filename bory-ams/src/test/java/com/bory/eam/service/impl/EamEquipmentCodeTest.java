package com.bory.eam.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.system.number.service.BusinessNumberService;

/**
 * 设备编号取自 EQUIPMENT 编号规则、且只在建档时取一次号的断言。
 * <p>
 * 反向守护三件事：把 {@code buildSnapshot} 改回复制资产编号会红（第 4 例）；
 * 把取号挪进 {@code buildSnapshot} 让同步也取号会红（第 5 例）；
 * 取号早于重复引入判定导致空号会红（第 3 例）。
 * </p>
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class EamEquipmentCodeTest
{
    private static final String GENERATED_CODE = "EQP-202612-00001";

    @Mock
    private EamEquipmentMapper equipmentMapper;

    @Mock
    private AssetInfoMapper assetInfoMapper;

    @Mock
    private AssetCategoryMapper assetCategoryMapper;

    @Mock
    private AssetEquipmentInfoMapper assetEquipmentInfoMapper;

    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private EamEquipmentServiceImpl service;

    /** 单测没有 Mapper 扫描，LambdaQueryWrapper 解析列名需要预先注册 TableInfo */
    @BeforeAll
    static void initTableInfo()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        for (Class<?> clazz : Arrays.asList(EamEquipment.class, AssetEquipmentInfo.class))
        {
            if (TableInfoHelper.getTableInfo(clazz) == null)
            {
                assistant.setCurrentNamespace(EamEquipmentMapper.class.getName());
                TableInfoHelper.initTableInfo(assistant, clazz);
            }
        }
    }

    private AssetInfo asset(Long id, String code, String name)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(id);
        asset.setCompanyId(7L);
        asset.setAssetCode(code);
        asset.setAssetName(name);
        asset.setCategoryId(500L);
        asset.setAssetStatus("IN_USE");
        return asset;
    }

    private AssetCategory categoryB()
    {
        AssetCategory category = new AssetCategory();
        category.setId(500L);
        category.setCategoryCode("B040208");
        category.setCategoryName("生产设备");
        category.setIsLeaf(1);
        return category;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Test
    void importTakesEquipCodeFromRuleNotFromAssetCode()
    {
        when(assetInfoMapper.selectById(1001L)).thenReturn(asset(1001L, "ZC-0001", "贴片机"));
        when(assetCategoryMapper.selectById(500L)).thenReturn(categoryB());
        when(equipmentMapper.selectCount(any())).thenReturn(0L);
        when(businessNumberService.generate(anyString(), any(Map.class))).thenReturn(GENERATED_CODE);

        assertEquals(1, service.importEquipments(List.of(1001L)).getSuccessCount());

        ArgumentCaptor<EamEquipment> captor = ArgumentCaptor.forClass(EamEquipment.class);
        verify(equipmentMapper).insert(captor.capture());
        assertEquals(GENERATED_CODE, captor.getValue().getEquipCode());
        assertEquals(Long.valueOf(1001L), captor.getValue().getAssetId());
        ArgumentCaptor<Map> ctx = ArgumentCaptor.forClass(Map.class);
        verify(businessNumberService).generate(eq("EQUIPMENT"), ctx.capture());
        assertEquals(Map.of(), ctx.getValue());
    }

    @Test
    void importTakesOneNumberPerInsertedAsset()
    {
        when(assetInfoMapper.selectById(1001L)).thenReturn(asset(1001L, "ZC-0001", "贴片机"));
        when(assetInfoMapper.selectById(1002L)).thenReturn(asset(1002L, "ZC-0002", "回流焊"));
        when(assetCategoryMapper.selectById(500L)).thenReturn(categoryB());
        when(equipmentMapper.selectCount(any())).thenReturn(0L);
        when(businessNumberService.generate(anyString(), any(Map.class))).thenReturn("EQP-202612-00001", "EQP-202612-00002");

        assertEquals(2, service.importEquipments(Arrays.asList(1001L, 1002L)).getSuccessCount());

        ArgumentCaptor<EamEquipment> captor = ArgumentCaptor.forClass(EamEquipment.class);
        verify(equipmentMapper, times(2)).insert(captor.capture());
        assertEquals(Arrays.asList("EQP-202612-00001", "EQP-202612-00002"),
                captor.getAllValues().stream().map(EamEquipment::getEquipCode).toList());
    }

    @Test
    void skippedAssetBurnsNoNumber()
    {
        when(assetInfoMapper.selectById(1001L)).thenReturn(asset(1001L, "ZC-0001", "贴片机"));
        when(assetCategoryMapper.selectById(500L)).thenReturn(categoryB());
        when(equipmentMapper.selectCount(any())).thenReturn(1L);

        var result = service.importEquipments(List.of(1001L));

        assertEquals(0, result.getSuccessCount());
        assertEquals(1, result.getSkipCount());
        verify(equipmentMapper, never()).insert(any(EamEquipment.class));
        verifyNoInteractions(businessNumberService);
    }

    @Test
    void buildSnapshotCarriesNoEquipCode()
    {
        EamEquipment snapshot = service.buildSnapshot(asset(1001L, "ZC-0001", "贴片机"), categoryB(), null);

        assertNull(snapshot.getEquipCode());
        assertEquals("贴片机", snapshot.getAssetName());
        assertEquals("B040208", snapshot.getCategoryCode());
    }

    @Test
    void syncRefreshesAssetFieldsWithoutRewritingEquipCode()
    {
        EamEquipment existing = new EamEquipment();
        existing.setId(9001L);
        existing.setAssetId(1001L);
        existing.setEquipCode(GENERATED_CODE);
        existing.setAssetName("旧名称");
        existing.setStatus("RUNNING");
        when(equipmentMapper.selectById(9001L)).thenReturn(existing);
        when(assetInfoMapper.selectById(1001L)).thenReturn(asset(1001L, "ZC-9999", "新名称"));
        when(assetCategoryMapper.selectById(500L)).thenReturn(categoryB());

        assertNull(service.syncAssetSnapshot(9001L));

        ArgumentCaptor<EamEquipment> captor = ArgumentCaptor.forClass(EamEquipment.class);
        verify(equipmentMapper).updateById(captor.capture());
        assertEquals(GENERATED_CODE, captor.getValue().getEquipCode());
        assertEquals("新名称", captor.getValue().getAssetName());
        verifyNoInteractions(businessNumberService);
    }

    @Test
    void importRejectsNonEquipmentCategoryWithoutTakingNumber()
    {
        AssetCategory categoryA = categoryB();
        categoryA.setCategoryCode("A010101");
        when(assetInfoMapper.selectById(1001L)).thenReturn(asset(1001L, "ZC-0001", "办公桌"));
        when(assetCategoryMapper.selectById(500L)).thenReturn(categoryA);

        var result = service.importEquipments(List.of(1001L));

        assertEquals(1, result.getSkipCount());
        verify(equipmentMapper, never()).insert(any(EamEquipment.class));
        verifyNoInteractions(businessNumberService);
    }
}
