package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetInspectionRecordDetail;
import com.bory.asset.domain.AssetInspectionTemplate;
import com.bory.asset.domain.AssetInspectionTemplateItem;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.dto.AssetInspectionExecuteDTO;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetInspectionRecordDetailMapper;
import com.bory.asset.mapper.AssetInspectionRecordMapper;
import com.bory.asset.mapper.AssetInspectionTemplateItemMapper;
import com.bory.asset.mapper.AssetInspectionTemplateMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.service.impl.AssetInspectionServiceImpl;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetInspectionServiceImplTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInfo.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInspectionRecord.class);
    }

    @Test
    @DisplayName("数值越界强制异常，同事务自动建维修单并把资产置 REPAIRING")
    void outOfRangeTriggersRepair()
    {
        AssetInfo asset = asset();
        AtomicReference<AssetInspectionRecord> record = new AtomicReference<>();
        AtomicReference<AssetRepairRecord> repair = new AtomicReference<>();
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        AssetInspectionServiceImpl service = service(asset, record, repair, List.of(), assetUpdate);

        AssetInspectionExecuteDTO dto = new AssetInspectionExecuteDTO();
        dto.setAssetId(1L);
        dto.setTemplateId(7L);
        dto.getItems().add(item(11L, new BigDecimal("50"), null));
        dto.getItems().add(item(12L, null, "NORMAL"));

        service.executeInspection(dto);

        assertEquals("ABNORMAL", record.get().getOverallResult());
        assertNotNull(record.get().getTriggeredRepairId());
        assertEquals("INS-20261202-0001", record.get().getRecordNo());
        assertEquals("INSPECTION", repair.get().getSourceType());
        assertEquals("PENDING", repair.get().getRepairStatus());
        assertEquals("REP-20261202-0001", repair.get().getRepairNo());
        assertEquals(400L, repair.get().getId().longValue());
        assertEquals(300L, repair.get().getSourceId().longValue());
        assertEquals(asset().getId(), repair.get().getAssetId());
        assertEquals("REPAIRING", asset.getAssetStatus());
        // 资产置 REPAIRING 走稀疏 update：只写状态与审计列，不整行回写
        String sets = assetUpdate.get().getSqlSet();
        assertTrue(hasSet(sets, "asset_status"));
        assertTrue(hasSet(sets, "update_by"));
        assertTrue(hasSet(sets, "update_by_name"));
        assertTrue(hasSet(sets, "update_time"));
    }

    @Test
    @DisplayName("已有未完结工单时复用，不重复建单，并幂等校正资产为 REPAIRING")
    void reusesOpenRepair()
    {
        AssetInfo asset = asset();
        AtomicReference<AssetInspectionRecord> record = new AtomicReference<>();
        AtomicReference<AssetRepairRecord> repair = new AtomicReference<>();
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        AssetRepairRecord open = new AssetRepairRecord();
        open.setId(500L);
        open.setRepairStatus("REPAIRING");
        AssetInspectionServiceImpl service = service(asset, record, repair, List.of(open), assetUpdate);

        AssetInspectionExecuteDTO dto = new AssetInspectionExecuteDTO();
        dto.setAssetId(1L);
        dto.setTemplateId(7L);
        dto.getItems().add(item(11L, new BigDecimal("50"), null));
        dto.getItems().add(item(12L, null, "NORMAL"));

        service.executeInspection(dto);

        assertEquals(500L, record.get().getTriggeredRepairId().longValue());
        assertNull(repair.get());
        assertEquals("REPAIRING", asset.getAssetStatus());
        assertTrue(hasSet(assetUpdate.get().getSqlSet(), "asset_status"));
    }

    @Test
    @DisplayName("字典外结论直接拒绝，不得落库或触发报修")
    void rejectsUnknownResult()
    {
        AssetInfo asset = asset();
        AssetInspectionServiceImpl service = service(asset, new AtomicReference<>(), new AtomicReference<>(),
                List.of(), new AtomicReference<>());

        AssetInspectionExecuteDTO dto = new AssetInspectionExecuteDTO();
        dto.setAssetId(1L);
        dto.setTemplateId(7L);
        dto.getItems().add(item(11L, new BigDecimal("20"), null));
        dto.getItems().add(item(12L, null, "FOO"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.executeInspection(dto));
        assertEquals("检查结论只能是 NORMAL/ABNORMAL：外观", ex.getMessage());
    }

    @Test
    @DisplayName("模板已被点检记录引用时禁止删除")
    void templateDeleteGuardedByRecords()
    {
        AssetInspectionServiceImpl service = service(asset(), new AtomicReference<>(), new AtomicReference<>(),
                List.of(), new AtomicReference<>());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.deleteTemplate(7L));
        assertEquals("模板已被点检记录引用，仅允许停用", ex.getMessage());
    }

    private static AssetInspectionExecuteDTO.ItemResult item(long templateItemId, BigDecimal val, String result)
    {
        AssetInspectionExecuteDTO.ItemResult item = new AssetInspectionExecuteDTO.ItemResult();
        item.setTemplateItemId(templateItemId);
        item.setMeasuredVal(val);
        item.setCheckResult(result);
        return item;
    }

    private static AssetInfo asset()
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(1L);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-0001");
        asset.setAssetName("注塑机");
        asset.setAssetCategory("EQUIPMENT");
        asset.setAssetStatus("IN_USE");
        return asset;
    }

    private static AssetInspectionServiceImpl service(AssetInfo asset, AtomicReference<AssetInspectionRecord> record,
            AtomicReference<AssetRepairRecord> repair, List<AssetRepairRecord> openRepairs,
            AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate)
    {
        AssetInspectionServiceImpl service = new AssetInspectionServiceImpl();
        AssetTestSupport.inject(service, AssetInspectionServiceImpl.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (m, a) -> {
                    if ("selectByIdForUpdate".equals(m))
                    {
                        return asset;
                    }
                    if ("update".equals(m))
                    {
                        @SuppressWarnings("unchecked")
                        LambdaUpdateWrapper<AssetInfo> wrapper = (LambdaUpdateWrapper<AssetInfo>) a[1];
                        assetUpdate.set(wrapper);
                        return 1;
                    }
                    throw new UnsupportedOperationException(m);
                }));
        AssetTestSupport.inject(service, AssetInspectionServiceImpl.class, "templateMapper",
                AssetTestSupport.proxy(AssetInspectionTemplateMapper.class, (m, a) -> {
                    if ("selectById".equals(m))
                    {
                        return template();
                    }
                    if ("selectCount".equals(m))
                    {
                        return 1L;
                    }
                    throw new UnsupportedOperationException(m);
                }));
        AssetTestSupport.inject(service, AssetInspectionServiceImpl.class, "templateItemMapper",
                AssetTestSupport.proxy(AssetInspectionTemplateItemMapper.class, (m, a) -> {
                    if ("selectList".equals(m))
                    {
                        return items();
                    }
                    throw new UnsupportedOperationException(m);
                }));
        AssetTestSupport.inject(service, AssetInspectionServiceImpl.class, "recordMapper",
                AssetTestSupport.proxy(AssetInspectionRecordMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "insert":
                            record.set((AssetInspectionRecord) a[0]);
                            ((AssetInspectionRecord) a[0]).setId(300L);
                            return 1;
                        case "update":
                            return 1;
                        case "selectCount":
                            return 1L;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetInspectionServiceImpl.class, "recordDetailMapper",
                AssetTestSupport.proxy(AssetInspectionRecordDetailMapper.class,
                        (m, a) -> a[0] instanceof AssetInspectionRecordDetail ? 1 : 1));
        AssetTestSupport.inject(service, AssetInspectionServiceImpl.class, "repairMapper",
                AssetTestSupport.proxy(AssetRepairRecordMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectList":
                            return openRepairs;
                        case "insert":
                            repair.set((AssetRepairRecord) a[0]);
                            ((AssetRepairRecord) a[0]).setId(400L);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        Map<String, String> codes = new LinkedHashMap<>();
        codes.put("ASSET_INSPECTION", "INS-20261202-0001");
        codes.put("ASSET_REPAIR", "REP-20261202-0001");
        AssetTestSupport.inject(service, AssetInspectionServiceImpl.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (m, a) -> codes.get((String) a[0])));
        return service;
    }

    private static AssetInspectionTemplate template()
    {
        AssetInspectionTemplate template = new AssetInspectionTemplate();
        template.setId(7L);
        template.setCompanyId(1L);
        template.setTemplateCode("TPL-01");
        template.setTemplateName("注塑机日点检");
        template.setAssetCategory("EQUIPMENT");
        template.setCycleType("DAILY");
        template.setStatus("0");
        return template;
    }

    private static List<AssetInspectionTemplateItem> items()
    {
        AssetInspectionTemplateItem numeric = new AssetInspectionTemplateItem();
        numeric.setId(11L);
        numeric.setTemplateId(7L);
        numeric.setItemName("油温");
        numeric.setValueType("NUMERIC");
        numeric.setLowerLimit(new BigDecimal("10"));
        numeric.setUpperLimit(new BigDecimal("30"));
        numeric.setSortOrder(1);

        AssetInspectionTemplateItem bool = new AssetInspectionTemplateItem();
        bool.setId(12L);
        bool.setTemplateId(7L);
        bool.setItemName("外观");
        bool.setValueType("BOOLEAN");
        bool.setSortOrder(2);

        return List.of(numeric, bool);
    }

    /** "column=#{...}" 形式的 set 片段按列名前缀匹配（逗号前导避免 update_by 误匹配 update_by_name） */
    private static boolean hasSet(String sqlSet, String column)
    {
        return sqlSet != null && ("," + sqlSet).contains("," + column + "=");
    }
}
