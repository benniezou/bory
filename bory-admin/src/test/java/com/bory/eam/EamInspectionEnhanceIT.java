package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetInfo;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.AssetInspectionItem;
import com.bory.eam.domain.AssetInspectionRecord;
import com.bory.eam.domain.AssetInspectionTemplate;
import com.bory.eam.domain.AssetInspectionTemplateItem;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.eam.domain.dto.AssetInspectionTemplateBundleDTO;
import com.bory.eam.mapper.AssetInspectionRecordMapper;
import com.bory.eam.service.IAssetInspectionItemService;
import com.bory.eam.service.IAssetInspectionRecordService;
import com.bory.eam.service.IAssetInspectionTemplateService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 点检增强验证（T9）：设备关联 + 服务端编码 + 异常自动报修幂等 + 设备过滤。
 *
 * @author bory
 * @date 2026-12-05
 */
class EamInspectionEnhanceIT extends AbstractEamIT
{
    @Autowired private IAssetInspectionRecordService recordService;
    @Autowired private IAssetInspectionItemService itemService;
    @Autowired private IAssetInspectionTemplateService templateService;
    @Autowired private AssetInspectionRecordMapper recordMapper;

    @Test
    @DisplayName("传equipId：服务端生成INSP单号、回填businessId/assetId、推导业务类型，并支持设备过滤")
    void createRecord_withEquipId_shouldGenerateNoAndLinkEquipment()
    {
        AssetInfo asset = newAsset("EAM-INSP-IT-001", "IN_USE");
        // SERVER 大类用于验证 businessType 推导映射
        assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, asset.getId())
                .set(AssetInfo::getAssetCategory, "SERVER"));
        EamEquipment equipment = importEquipment(asset);

        Long recordId = recordService.createRecord(passBundle(equipment.getId(), "PASS"));

        AssetInspectionRecord record = recordMapper.selectById(recordId);
        assertTrue(record.getInspectionNo().matches("INSP\\d{11}"),
                "点检单号应为 INSP+yyyyMM+5位流水，实际: " + record.getInspectionNo());
        assertEquals(equipment.getId(), record.getBusinessId(), "businessId 应回填设备ID");
        assertEquals(asset.getId(), record.getAssetId(), "assetId 应回填设备关联资产");
        assertEquals("SERVER", record.getBusinessType(), "SERVER 资产应映射 SERVER 业务类型");

        // 设备编码过滤：命中本设备资产的点检记录
        AssetInspectionRecord query = new AssetInspectionRecord();
        query.setEquipCode(equipment.getEquipCode());
        List<AssetInspectionRecord> hit = recordService.pageRecords(new Page<>(1, 10), query).getRecords();
        assertFalse(hit.isEmpty(), "按设备编码过滤应命中所建记录");
        assertTrue(hit.stream().allMatch(r -> asset.getId().equals(r.getAssetId())),
                "过滤结果应仅限该设备的资产");
    }

    @Test
    @DisplayName("点检异常：自动生成且仅生成一条INSPECTION来源PENDING维修单（重复提交不新增）")
    void abnormalRecord_shouldCreateSingleRepairOrder()
    {
        AssetInfo asset = newAsset("EAM-INSP-IT-002", "IN_USE");
        EamEquipment equipment = importEquipment(asset);

        Long recordId = recordService.createRecord(passBundle(equipment.getId(), "ABNORMAL"));
        AssetInspectionRecord record = recordMapper.selectById(recordId);

        Long exists = assetRepairRecordMapper.selectCount(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getSourceType, "INSPECTION")
                .eq(AssetRepairRecord::getSourceId, recordId));
        assertEquals(1L, exists, "异常点检应自动生成一张维修单");

        AssetRepairRecord repair = assetRepairRecordMapper.selectOne(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getSourceType, "INSPECTION")
                .eq(AssetRepairRecord::getSourceId, recordId));
        assertEquals("PENDING", repair.getRepairStatus(), "自动维修单应为待维修");
        assertNotNull(repair.getRepairNo(), "自动维修单应有编码");
        assertTrue(repair.getFaultDesc().contains(record.getInspectionNo()), "故障描述应带出点检单号");
        assertEquals(asset.getId(), repair.getAssetId());
        assertEquals(1L, repair.getCompanyId(), "自动维修单应与维修域默认公司同口径");
        assertEquals("INSPECTION", repair.getSourceType());
        assertEquals(asset.getAssetCode(), repair.getAssetCode(), "应快照资产编码");

        // 幂等：再次提交相同记录（UPDATE 同 result=ABNORMAL）不新增维修单
        AssetInspectionRecord update = new AssetInspectionRecord();
        update.setId(recordId);
        update.setVersion(record.getVersion());
        update.setAssetId(asset.getId());
        update.setInspectionResult("ABNORMAL");
        AssetInspectionRecordBundleDTO updateBundle = new AssetInspectionRecordBundleDTO();
        updateBundle.setRecord(update);
        recordService.updateRecord(updateBundle);

        Long existsAfter = assetRepairRecordMapper.selectCount(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getSourceType, "INSPECTION")
                .eq(AssetRepairRecord::getSourceId, recordId));
        assertEquals(1L, existsAfter, "重复提交不得重复生成维修单");
    }

    @Test
    @DisplayName("资产已有未完结维修单：异常点检不重复排队，点检本身仍成功")
    void abnormalRecord_withOpenRepair_shouldNotQueueDuplicate()
    {
        AssetInfo asset = newAsset("EAM-INSP-IT-004", "IN_USE");
        EamEquipment equipment = importEquipment(asset);
        // 模拟已存在的人工待维修单（维修域不变量：同资产至多一张未完结工单）
        AssetRepairRecord manual = new AssetRepairRecord();
        manual.setCompanyId(1L);
        manual.setRepairNo("IT-MANUAL-REPAIR-004");
        manual.setAssetId(asset.getId());
        manual.setAssetCode(asset.getAssetCode());
        manual.setAssetName(asset.getAssetName());
        manual.setSourceType("MANUAL");
        manual.setFaultDesc("人工报修在途");
        manual.setRepairStatus("PENDING");
        manual.setRepairCost(BigDecimal.ZERO);
        assetRepairRecordMapper.insert(manual);

        Long recordId = recordService.createRecord(passBundle(equipment.getId(), "ABNORMAL"));
        assertNotNull(recordMapper.selectById(recordId), "点检单应成功落库");

        Long inspectionRepairs = assetRepairRecordMapper.selectCount(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getSourceType, "INSPECTION")
                .eq(AssetRepairRecord::getSourceId, recordId));
        assertEquals(0L, inspectionRepairs, "已有未完结工单时不得重复排队自动报修");
    }

    @Test
    @DisplayName("报废设备：拒绝点检")
    void scrappedEquipment_shouldBeRejected()
    {
        AssetInfo asset = newAsset("EAM-INSP-IT-003", "IN_USE");
        EamEquipment equipment = importEquipment(asset);
        equipmentMapper.update(null, new LambdaUpdateWrapper<EamEquipment>()
                .eq(EamEquipment::getId, equipment.getId())
                .set(EamEquipment::getStatus, "SCRAPPED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> recordService.createRecord(passBundle(equipment.getId(), "PASS")));
        assertTrue(ex.getMessage().contains("报废"), "报废设备应给出明确提示");
    }

    @Test
    @DisplayName("记录分页：日期区间过滤生效，行内回填设备编码/名称")
    void pageRecords_dateRange_shouldFilterAndFillEquipmentDisplay()
    {
        AssetInfo asset = newAsset("EAM-INSP-IT-005", "IN_USE");
        EamEquipment equipment = importEquipment(asset);

        // 3 天前的旧记录（不应落入当天区间）
        AssetInspectionRecordBundleDTO oldBundle = passBundle(equipment.getId(), "PASS");
        oldBundle.getRecord().setInspectionDate(LocalDateTime.now().minusDays(3));
        recordService.createRecord(oldBundle);
        // 当天新记录
        AssetInspectionRecordBundleDTO todayBundle = passBundle(equipment.getId(), "PASS");
        todayBundle.getRecord().setInspectionDate(LocalDateTime.now());
        Long todayId = recordService.createRecord(todayBundle);

        AssetInspectionRecord query = new AssetInspectionRecord();
        Map<String, Object> params = new HashMap<>();
        params.put("beginTime", LocalDate.now().toString());
        params.put("endTime", LocalDate.now().toString());
        query.setParams(params);
        query.setEquipCode(equipment.getEquipCode());
        List<AssetInspectionRecord> hit = recordService.pageRecords(new Page<>(1, 10), query).getRecords();

        assertEquals(1, hit.size(), "日期区间应只命中当天记录");
        assertEquals(todayId, hit.get(0).getId());
        assertEquals(equipment.getEquipCode(), hit.get(0).getEquipCode(), "列表行应回填设备编码");
        assertEquals(equipment.getAssetName(), hit.get(0).getEquipName(), "列表行应回填设备名称");

        // 详情 bundle 同样应回填设备展示（详情弹窗依赖）
        AssetInspectionRecordBundleDTO bundle = recordService.getRecordBundle(todayId);
        assertEquals(equipment.getEquipCode(), bundle.getRecord().getEquipCode(), "详情应回填设备编码");
        assertEquals(equipment.getAssetName(), bundle.getRecord().getEquipName(), "详情应回填设备名称");

        // 设备逻辑删除后：列表应以资产快照兜底展示，避免历史记录丢失设备信息
        equipmentMapper.deleteById(equipment.getId());
        AssetInspectionRecord fallbackQuery = new AssetInspectionRecord();
        fallbackQuery.setParams(params);
        AssetInspectionRecord fallbackRow = recordService.pageRecords(new Page<>(1, 10), fallbackQuery).getRecords()
                .stream().filter(r -> todayId.equals(r.getId())).findFirst().orElseThrow();
        assertEquals(asset.getAssetCode(), fallbackRow.getEquipCode(), "设备删除后应以资产编码兜底");
        assertEquals(asset.getAssetName(), fallbackRow.getEquipName(), "设备删除后应以资产名称兜底");
    }

    @Test
    @DisplayName("模板详情：模板项回填项目库名称/检查方式/库默认值")
    void templateBundle_shouldFillItemLibraryDisplay()
    {
        AssetInspectionItem item = new AssetInspectionItem();
        item.setItemCode("IT-ITEM-001");
        item.setItemName("主轴温度");
        item.setCheckMethod("INSTRUMENT");
        item.setStandardValue("≤75");
        item.setMinValue(new BigDecimal("0"));
        item.setMaxValue(new BigDecimal("75"));
        item.setUnit("℃");
        Long itemId = itemService.createItem(item);

        AssetInspectionTemplate template = new AssetInspectionTemplate();
        template.setTemplateCode("IT-TPL-001");
        template.setTemplateName("IT点检模板");
        template.setBusinessType("EQUIPMENT");
        template.setInspectionType("DAILY");
        template.setTemplateVersion(1);
        template.setStatus("0");
        AssetInspectionTemplateItem tplItem = new AssetInspectionTemplateItem();
        tplItem.setItemId(itemId);
        AssetInspectionTemplateBundleDTO dto = new AssetInspectionTemplateBundleDTO();
        dto.setTemplate(template);
        dto.setItems(List.of(tplItem));
        Long templateId = templateService.createTemplate(dto);

        AssetInspectionTemplateBundleDTO bundle = templateService.getTemplateBundle(templateId);
        assertEquals(1, bundle.getItems().size());
        AssetInspectionTemplateItem filled = bundle.getItems().get(0);
        assertEquals("IT-ITEM-001", filled.getItemCode());
        assertEquals("主轴温度", filled.getItemName());
        assertEquals("INSTRUMENT", filled.getCheckMethod());
        assertEquals("℃", filled.getUnit());
        assertEquals("≤75", filled.getItemStandardValue());
        assertEquals(0, new BigDecimal("0").compareTo(filled.getItemMinValue()));
        assertEquals(0, new BigDecimal("75").compareTo(filled.getItemMaxValue()));
    }

    /** 构造点检提交 bundle（明细留空，仅验证主记录增强逻辑） */
    private AssetInspectionRecordBundleDTO passBundle(Long equipId, String result)
    {
        AssetInspectionRecord record = new AssetInspectionRecord();
        record.setTemplateId(1L);
        record.setTemplateVersion(1);
        record.setInspectorId(1L);
        record.setInspectionStatus("SUBMITTED");
        record.setInspectionResult(result);
        if ("ABNORMAL".equals(result))
        {
            record.setAbnormalCount(1);
        }
        AssetInspectionRecordBundleDTO bundle = new AssetInspectionRecordBundleDTO();
        bundle.setEquipId(equipId);
        bundle.setRecord(record);
        return bundle;
    }

    /** 通过引入服务生成设备快照（保证与 T5 口径一致） */
    private EamEquipment importEquipment(AssetInfo asset)
    {
        equipmentService.importEquipments(List.of(asset.getId()));
        EamEquipment equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        assertNotNull(equipment, "设备应引入成功");
        return equipment;
    }
}
