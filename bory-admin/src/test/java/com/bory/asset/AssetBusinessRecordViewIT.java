package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.dto.AssetScrapDTO;
import com.bory.asset.domain.vo.AssetTimelineVO;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.service.IAssetInfoService;
import com.bory.asset.service.IAssetScrapService;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.AssetInspectionRecord;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.mapper.AssetInspectionRecordMapper;
import com.bory.eam.mapper.AssetRepairRecordMapper;
import com.bory.eam.mapper.EamEquipmentMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产域只读投影（AssetBusinessRecordViewMapper）运行时验证。
 * <p>
 * 点检代码已迁入 bory-eam，资产域以原生 SQL 投影读取旧表：
 * 本测试用 eam 侧 Mapper 写入点检记录，验证资产时间轴与删除守卫两条既有调用路径行为不变。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@SpringBootTest
@Transactional
class AssetBusinessRecordViewIT
{
    @Autowired private IAssetInfoService assetInfoService;
    @Autowired private IAssetScrapService assetScrapService;
    @Autowired private AssetInfoMapper assetInfoMapper;
    @Autowired private AssetCategoryMapper assetCategoryMapper;
    @Autowired private AssetInspectionRecordMapper inspectionRecordMapper;
    @Autowired private AssetRepairRecordMapper repairRecordMapper;
    @Autowired private EamEquipmentMapper eamEquipmentMapper;

    @Test
    @DisplayName("时间轴：投影读取点检记录并生成 INSPECTION 事件")
    void selectTimeline_shouldIncludeInspectionEventViaProjection()
    {
        AssetInfo asset = newIdleAsset("IT-PROJ-TL");
        String inspectionNo = insertInspectionRecord(asset.getId(), "ABNORMAL");

        List<AssetTimelineVO> timeline = assetInfoService.selectTimeline(asset.getId());

        AssetTimelineVO event = timeline.stream()
                .filter(item -> "INSPECTION".equals(item.getBizType()))
                .findFirst().orElse(null);
        assertNotNull(event, "时间轴应包含投影读取到的点检事件");
        assertEquals(inspectionNo, event.getBizNo());
        assertEquals("ABNORMAL", event.getContent());
        assertNotNull(event.getOccurTime(), "点检事件发生时间应非空");
    }

    @Test
    @DisplayName("删除守卫：存在点检记录时拒绝删除并提示走报废流程")
    void deleteAsset_shouldRejectWhenInspectionRecordExists()
    {
        AssetInfo asset = newIdleAsset("IT-PROJ-DEL");
        insertInspectionRecord(asset.getId(), "PASS");

        ServiceException error = assertThrows(ServiceException.class,
                () -> assetInfoService.deleteAsset(asset.getId()));
        assertTrue(error.getMessage().contains("请走报废流程"),
                "应提示存在业务记录并引导走报废流程，实际：" + error.getMessage());
        assertNotNull(assetInfoMapper.selectById(asset.getId()), "守卫拒绝后资产不得被删除");
    }

    @Test
    @DisplayName("删除守卫：逻辑删除的点检记录不计入业务记录")
    void deleteAsset_shouldIgnoreLogicDeletedInspectionRecord()
    {
        AssetInfo asset = newIdleAsset("IT-PROJ-DEL2");
        AssetInspectionRecord record = insertInspectionRecordEntity(asset.getId(), "PASS");
        inspectionRecordMapper.deleteById(record.getId());

        // 逻辑删除后投影应过滤该行，删除守卫放行（AssetInfo 为 @TableLogic，删除后 selectById 不可见）
        assertTrue(assetInfoService.selectTimeline(asset.getId()).stream()
                .noneMatch(item -> "INSPECTION".equals(item.getBizType())), "已删除记录不应出现在时间轴");
        assetInfoService.deleteAsset(asset.getId());
        assertNull(assetInfoMapper.selectById(asset.getId()), "删除后资产逻辑删除不可见");
    }

    @Test
    @DisplayName("时间轴：投影读取维修工单并生成 REPAIR 事件")
    void selectTimeline_shouldIncludeRepairEventViaProjection()
    {
        AssetInfo asset = newIdleAsset("IT-PROJ-RP");
        String repairNo = insertRepairRecord(asset.getId(), "PENDING");

        AssetTimelineVO event = assetInfoService.selectTimeline(asset.getId()).stream()
                .filter(item -> "REPAIR".equals(item.getBizType()))
                .findFirst().orElse(null);
        assertNotNull(event, "时间轴应包含投影读取到的维修事件");
        assertEquals(repairNo, event.getBizNo());
        assertEquals("测试维修故障", event.getContent());
        assertNotNull(event.getOccurTime(), "未完结工单应回退到创建时间，发生时间非空");
    }

    @Test
    @DisplayName("删除守卫：存在维修工单时拒绝删除并提示走报废流程")
    void deleteAsset_shouldRejectWhenRepairRecordExists()
    {
        AssetInfo asset = newIdleAsset("IT-PROJ-RPD");
        insertRepairRecord(asset.getId(), "COMPLETED");

        ServiceException error = assertThrows(ServiceException.class,
                () -> assetInfoService.deleteAsset(asset.getId()));
        assertTrue(error.getMessage().contains("请走报废流程"),
                "应提示存在业务记录并引导走报废流程，实际：" + error.getMessage());
        assertNotNull(assetInfoMapper.selectById(asset.getId()), "守卫拒绝后资产不得被删除");
    }

    @Test
    @DisplayName("报废守卫：投影统计未完结工单并拦截报废")
    void createScrap_shouldRejectWhenOpenRepairExists()
    {
        AssetInfo asset = newIdleAsset("IT-PROJ-SCR");
        insertRepairRecord(asset.getId(), "PENDING");

        AssetScrapDTO dto = new AssetScrapDTO();
        dto.setAssetId(asset.getId());
        dto.setScrapReason("测试报废");
        ServiceException error = assertThrows(ServiceException.class, () -> assetScrapService.createScrap(dto));
        assertTrue(error.getMessage().contains("存在未完结维修单"),
                "应按既有口径提示未完结维修单，实际：" + error.getMessage());
        assertEquals("IDLE", assetInfoMapper.selectById(asset.getId()).getAssetStatus(), "守卫拒绝后资产状态不变");
    }

    @Test
    @DisplayName("删除守卫：资产已引入 EAM 设备档案时拒绝删除")
    void deleteAsset_shouldRejectWhenEamEquipmentExists()
    {
        AssetInfo asset = newIdleAsset("IT-PROJ-EAM");
        // 引入后设备档案为孤儿风险源：即使资产保持 IDLE 也不得删除（design §5.1 双轨一致性）
        EamEquipment equipment = new EamEquipment();
        equipment.setCompanyId(1L);
        equipment.setAssetId(asset.getId());
        equipment.setEquipCode(asset.getAssetCode());
        equipment.setAssetName(asset.getAssetName());
        equipment.setStatus("STANDBY");
        eamEquipmentMapper.insert(equipment);

        ServiceException error = assertThrows(ServiceException.class,
                () -> assetInfoService.deleteAsset(asset.getId()));
        assertTrue(error.getMessage().contains("请走报废流程"), "实际：" + error.getMessage());
        assertNotNull(assetInfoMapper.selectById(asset.getId()), "守卫拒绝后资产不得被删除");
    }

    /** 构造一条闲置（IDLE）B 门类资产，补全必填无默认列 */
    private AssetInfo newIdleAsset(String code)
    {
        AssetCategory category = assetCategoryMapper.selectOne(new LambdaQueryWrapper<AssetCategory>()
                .likeRight(AssetCategory::getCategoryCode, "B").eq(AssetCategory::getStatus, 1).last("LIMIT 1"));
        assertNotNull(category, "测试库需存在 B 设备门类分类");
        AssetInfo asset = new AssetInfo();
        asset.setCompanyId(1L);
        asset.setAssetCode(code);
        asset.setAssetName("投影测试资产-" + code);
        asset.setAssetCategory("通用资产");
        asset.setAcquisitionType("DOMESTIC");
        asset.setUnit("台");
        asset.setCategoryId(category.getId());
        asset.setCategoryCode(category.getCategoryCode());
        asset.setCategoryName(category.getCategoryName());
        asset.setAssetStatus("IDLE");
        asset.setOriginalValue(new BigDecimal("12000.00"));
        asset.setEnableDate(LocalDate.of(2025, 1, 15));
        assetInfoMapper.insert(asset);
        return asset;
    }

    /** 写入一条点检记录（必填无默认列：inspection_no/business_type/business_id/template_id/inspector_id） */
    private String insertInspectionRecord(Long assetId, String result)
    {
        return insertInspectionRecordEntity(assetId, result).getInspectionNo();
    }

    private AssetInspectionRecord insertInspectionRecordEntity(Long assetId, String result)
    {
        AssetInspectionRecord record = new AssetInspectionRecord();
        record.setCompanyId(1L);
        record.setInspectionNo("IT-INSP-" + System.nanoTime());
        record.setBusinessType("EQUIPMENT");
        record.setBusinessId(assetId);
        record.setAssetId(assetId);
        record.setTemplateId(1L);
        record.setInspectorId(1L);
        record.setInspectionDate(LocalDateTime.now());
        record.setInspectionResult(result);
        inspectionRecordMapper.insert(record);
        return record;
    }

    /** 写入一条维修工单（资产维表的必填列：repair_no/asset_id/repair_status/company_id） */
    private String insertRepairRecord(Long assetId, String status)
    {
        AssetRepairRecord record = new AssetRepairRecord();
        record.setCompanyId(1L);
        record.setRepairNo("IT-REPAIR-" + System.nanoTime());
        record.setAssetId(assetId);
        record.setAssetCode("IT-REPAIR-ASSET");
        record.setAssetName("投影测试资产");
        record.setFaultDesc("测试维修故障");
        record.setRepairStatus(status);
        repairRecordMapper.insert(record);
        return record.getRepairNo();
    }
}
