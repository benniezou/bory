package com.bory.eam.equipment.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.bory.eam.equipment.service.impl.EamEquipmentServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableFieldInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.port.AssetArchivePort;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;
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
class EamEquipmentCodeTest {

    private static final String GENERATED_CODE = "EQP-202612-00001";

    @Mock
    private EamEquipmentMapper equipmentMapper;

    @Mock
    private AssetArchivePort assetArchivePort;

    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private EamEquipmentServiceImpl service;

    /**
     * 单测没有 Mapper 扫描，LambdaQueryWrapper 解析列名需要预先注册 TableInfo
     */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        if (TableInfoHelper.getTableInfo(EamEquipment.class) == null) {
            assistant.setCurrentNamespace(EamEquipmentMapper.class.getName());
            TableInfoHelper.initTableInfo(assistant, EamEquipment.class);
        }
    }

    private AssetArchivePort.AssetSnapshot asset(Long id, String code, String name) {
        AssetArchivePort.AssetSnapshot asset = new AssetArchivePort.AssetSnapshot();
        asset.setId(id);
        asset.setAssetCode(code);
        asset.setAssetName(name);
        asset.setCategoryId(500L);
        asset.setAssetStatus("IN_USE");
        return asset;
    }

    private AssetArchivePort.AssetCategoryRef categoryB() {
        AssetArchivePort.AssetCategoryRef category = new AssetArchivePort.AssetCategoryRef();
        category.setId(500L);
        category.setCategoryCode("B040208");
        category.setCategoryName("生产设备");
        category.setIsLeaf(1);
        return category;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    @Test
    void importTakesEquipCodeFromRuleNotFromAssetCode() {
        when(assetArchivePort.findAssetById(1001L)).thenReturn(asset(1001L, "ZC-0001", "贴片机"));
        when(assetArchivePort.findCategoryById(500L)).thenReturn(categoryB());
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
    void importTakesOneNumberPerInsertedAsset() {
        when(assetArchivePort.findAssetById(1001L)).thenReturn(asset(1001L, "ZC-0001", "贴片机"));
        when(assetArchivePort.findAssetById(1002L)).thenReturn(asset(1002L, "ZC-0002", "回流焊"));
        when(assetArchivePort.findCategoryById(500L)).thenReturn(categoryB());
        when(equipmentMapper.selectCount(any())).thenReturn(0L);
        when(businessNumberService.generate(anyString(), any(Map.class))).thenReturn("EQP-202612-00001", "EQP-202612-00002");
        assertEquals(2, service.importEquipments(Arrays.asList(1001L, 1002L)).getSuccessCount());
        ArgumentCaptor<EamEquipment> captor = ArgumentCaptor.forClass(EamEquipment.class);
        verify(equipmentMapper, times(2)).insert(captor.capture());
        assertEquals(Arrays.asList("EQP-202612-00001", "EQP-202612-00002"), captor.getAllValues().stream().map(EamEquipment::getEquipCode).toList());
    }

    @Test
    void skippedAssetBurnsNoNumber() {
        when(assetArchivePort.findAssetById(1001L)).thenReturn(asset(1001L, "ZC-0001", "贴片机"));
        when(assetArchivePort.findCategoryById(500L)).thenReturn(categoryB());
        when(equipmentMapper.selectCount(any())).thenReturn(1L);
        var result = service.importEquipments(List.of(1001L));
        assertEquals(0, result.getSuccessCount());
        assertEquals(1, result.getSkipCount());
        verify(equipmentMapper, never()).insert(any(EamEquipment.class));
        verifyNoInteractions(businessNumberService);
    }

    @Test
    void buildSnapshotDerivesFieldsFromAssetWithoutLegacyExtension()
    {
        AssetArchivePort.AssetSnapshot asset = asset(1001L, "ZC-0001", "贴片机");
        asset.setSpecModel("X100");
        asset.setBrand("BORY");
        asset.setSerialNo("SN-001");
        asset.setPurchaseDate(LocalDate.of(2025, 1, 2));
        EamEquipment snapshot = service.buildSnapshot(asset, categoryB());
        assertEquals("X100", snapshot.getModelSpec());
        assertEquals("BORY", snapshot.getManufacturer());
        assertEquals("SN-001", snapshot.getSerialNo());
        assertEquals(LocalDate.of(2025, 1, 2), snapshot.getEnableDate());
        assertEquals(0L, snapshot.getFactoryId());
        assertEquals("", snapshot.getPlantCode());
    }

    @Test
    void buildSnapshotCarriesNoEquipCode() {
        EamEquipment snapshot = service.buildSnapshot(asset(1001L, "ZC-0001", "贴片机"), categoryB());
        assertNull(snapshot.getEquipCode());
        assertEquals("贴片机", snapshot.getAssetName());
        assertEquals("B040208", snapshot.getCategoryCode());
        // md_equipment 的 NOT NULL 列必须显式给值，缺一个就 1048（严格模式）
        assertEquals("ZC-0001", snapshot.getAssetCode());
        assertEquals("PRODUCTION", snapshot.getEquipmentType());
        assertEquals("ASSET_IMPORT", snapshot.getManagementSource());
    }

    /**
     * B03/B05 是补的两档，B010101 必须抢在 B01 前面，否则服务器全被并进 COMPUTE 口径
     */
    @Test
    void equipmentTypeFollowsCategoryPrefixOrder() {
        assertEquals("SERVER", typeOf("B010101"));
        assertEquals("COMPUTER", typeOf("B010203"));
        assertEquals("TRANSPORT", typeOf("B0301"));
        assertEquals("AUXILIARY", typeOf("B05"));
        assertEquals("INSPECTION", typeOf("B08"));
        assertEquals("OTHER", typeOf("C01"));
        assertEquals("OTHER", typeOf(null));
    }

    private String typeOf(String categoryCode) {
        AssetArchivePort.AssetCategoryRef category = categoryB();
        category.setCategoryCode(categoryCode);
        return service.buildSnapshot(asset(1001L, "ZC-0001", "贴片机"), category).getEquipmentType();
    }

    /**
     * 读取侧切换的列词表断言：Java 属性名与前端 JSON 字段不动，落点必须是 md_equipment 的列名。
     * <p>
     * 反向守护：把 {@code @TableName} 改回 eam_equipment 会红；某一列漏换算（还是 equip_code）
     * 会红；把 asset_info 派生的四列写成真列（等于把资产快照复制一份到设备表）也会红。
     * </p>
     */
    @Test
    void entityMapsIdentityMasterColumnsOnly() {
        TableInfo info = TableInfoHelper.getTableInfo(EamEquipment.class);
        assertEquals("md_equipment", info.getTableName());
        Map<String, String> columnByProperty = new HashMap<>();
        for (TableFieldInfo field : info.getFieldList()) {
            columnByProperty.put(field.getProperty(), field.getColumn());
        }
        Map<String, String> expected = Map.ofEntries(
                Map.entry("factoryId", "factory_id"),
                Map.entry("plantCode", "plant_code"),
                Map.entry("assetId", "asset_id"),
                Map.entry("equipCode", "equipment_code"),
                Map.entry("assetCode", "asset_code"),
                Map.entry("assetName", "equipment_name"),
                Map.entry("categoryCode", "equipment_category"),
                Map.entry("equipmentType", "equipment_type"),
                Map.entry("managementSource", "management_source"),
                Map.entry("modelSpec", "equipment_model"),
                Map.entry("manufacturer", "manufacturer"),
                Map.entry("serialNo", "serial_number"),
                Map.entry("enableDate", "commission_date"),
                Map.entry("status", "equipment_status"),
                Map.entry("workshop", "workshop"),
                Map.entry("lineName", "line_name"),
                Map.entry("responsiblePerson", "responsible_person"),
                Map.entry("updateByName", "update_by_name"),
                Map.entry("remark", "remark"),
                Map.entry("gmtCreate", "create_time"),
                Map.entry("createBy", "create_by"),
                Map.entry("gmtModified", "update_time"),
                Map.entry("updateBy", "update_by"),
                Map.entry("isDeleted", "is_deleted"),
                Map.entry("version", "version"));
        assertEquals(expected, columnByProperty);
        for (String derived : List.of("categoryId", "categoryName", "unit", "assetValue")) {
            assertFalse(columnByProperty.containsKey(derived), derived + " 应由 asset_info 现取，不该在设备表复制一份");
        }
    }

    @Test
    void syncRefreshesAssetFieldsWithoutRewritingEquipCode() {
        EamEquipment existing = new EamEquipment();
        existing.setId(9001L);
        existing.setAssetId(1001L);
        existing.setEquipCode(GENERATED_CODE);
        existing.setAssetName("旧名称");
        existing.setStatus("RUNNING");
        when(equipmentMapper.selectById(9001L)).thenReturn(existing);
        when(assetArchivePort.findAssetById(1001L)).thenReturn(asset(1001L, "ZC-9999", "新名称"));
        when(assetArchivePort.findCategoryById(500L)).thenReturn(categoryB());
        assertNull(service.syncAssetSnapshot(9001L));
        ArgumentCaptor<EamEquipment> captor = ArgumentCaptor.forClass(EamEquipment.class);
        verify(equipmentMapper).updateById(captor.capture());
        assertEquals(GENERATED_CODE, captor.getValue().getEquipCode());
        assertEquals("新名称", captor.getValue().getAssetName());
        verifyNoInteractions(businessNumberService);
    }

    @Test
    void importRejectsNonEquipmentCategoryWithoutTakingNumber() {
        AssetArchivePort.AssetCategoryRef categoryA = categoryB();
        categoryA.setCategoryCode("A010101");
        when(assetArchivePort.findAssetById(1001L)).thenReturn(asset(1001L, "ZC-0001", "办公桌"));
        when(assetArchivePort.findCategoryById(500L)).thenReturn(categoryA);
        var result = service.importEquipments(List.of(1001L));
        assertEquals(1, result.getSkipCount());
        verify(equipmentMapper, never()).insert(any(EamEquipment.class));
        verifyNoInteractions(businessNumberService);
    }
}
