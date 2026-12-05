package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.dto.AssetRepairCompleteDTO;
import com.bory.eam.domain.dto.AssetRepairCreateDTO;
import com.bory.eam.service.IAssetRepairService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 维修工单时间轴增强验证（T8）：故障类型、开始维修时间、停机分钟。
 * <p>
 * 迁移后维修服务位于 bory-eam，工单表仍为 asset_repair_record；全程事务回滚。
 * 完工时间复用既有 completed_time，不新增列。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@SpringBootTest
@Transactional
class EamRepairTimelineIT extends AbstractEamIT
{
    @Autowired private IAssetRepairService repairService;

    @Test
    @DisplayName("报修→开始→完结：故障类型/开始时间/停机分钟全链路落库")
    void repairLifecycle_shouldRecordFaultTypeStartTimeAndDowntime()
    {
        AssetInfo asset = newAsset("EAM-REPAIR-IT-001", "IN_USE");

        AssetRepairCreateDTO create = new AssetRepairCreateDTO();
        create.setAssetId(asset.getId());
        create.setFaultDesc("电机异响");
        create.setFaultType("MECHANICAL");
        Long repairId = repairService.createRepair(create);

        AssetRepairRecord created = assetRepairRecordMapper.selectById(repairId);
        assertEquals("MECHANICAL", created.getFaultType(), "报修应落故障类型");
        assertEquals("PENDING", created.getRepairStatus());
        assertEquals("REPAIRING", assetInfoMapper.selectById(asset.getId()).getAssetStatus(),
                "报修后资产应置维修中");

        repairService.startRepair(repairId);
        AssetRepairRecord started = assetRepairRecordMapper.selectById(repairId);
        assertEquals("REPAIRING", started.getRepairStatus());
        assertNotNull(started.getStartTime(), "开始维修应记录开始时间");

        // 回拨开始时间 90 分钟，验证停机分钟 = 完工时间 - 开始时间
        assetRepairRecordMapper.update(null, new LambdaUpdateWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getId, repairId)
                .set(AssetRepairRecord::getStartTime, LocalDateTime.now().minusMinutes(90)));

        AssetRepairCompleteDTO complete = new AssetRepairCompleteDTO();
        complete.setId(repairId);
        complete.setRepairPersonName("测试维修人");
        complete.setOtherCost(new BigDecimal("100.00"));
        complete.setSolutionDesc("更换轴承");
        repairService.completeRepair(complete);

        AssetRepairRecord completed = assetRepairRecordMapper.selectById(repairId);
        assertEquals("COMPLETED", completed.getRepairStatus());
        assertNotNull(completed.getCompletedTime(), "完结应写完工时间");
        assertEquals(90, completed.getDowntimeMinutes(), "停机分钟应为完工-开始（90 分钟）");
    }

    @Test
    @DisplayName("未开始直接完结（PENDING→COMPLETED）：停机分钟保持默认 0")
    void completeRepair_withoutStart_shouldKeepDowntimeDefault()
    {
        AssetInfo asset = newAsset("EAM-REPAIR-IT-002", "IN_USE");
        Long repairId = repairService.createRepair(createDto(asset.getId(), "电源故障"));

        AssetRepairCompleteDTO complete = new AssetRepairCompleteDTO();
        complete.setId(repairId);
        complete.setRepairPersonName("测试维修人");
        complete.setOtherCost(BigDecimal.ZERO);
        complete.setSolutionDesc("更换电源");
        repairService.completeRepair(complete);

        AssetRepairRecord completed = assetRepairRecordMapper.selectById(repairId);
        assertEquals("COMPLETED", completed.getRepairStatus());
        assertEquals(0, completed.getDowntimeMinutes(), "未开始维修的工单停机分钟保持默认 0");
    }

    @Test
    @DisplayName("开始后置为无法修复：写完工时间与停机分钟（资产保持维修中）")
    void markUnrepairable_shouldRecordCompletionAndDowntime()
    {
        AssetInfo asset = newAsset("EAM-REPAIR-IT-003", "IN_USE");
        Long repairId = repairService.createRepair(createDto(asset.getId(), "主板烧毁"));
        repairService.startRepair(repairId);

        assetRepairRecordMapper.update(null, new LambdaUpdateWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getId, repairId)
                .set(AssetRepairRecord::getStartTime, LocalDateTime.now().minusMinutes(30)));

        repairService.markUnrepairable(repairId, "维修成本高于重置成本");
        AssetRepairRecord unrepairable = assetRepairRecordMapper.selectById(repairId);
        assertEquals("UNREPAIRABLE", unrepairable.getRepairStatus());
        assertNotNull(unrepairable.getCompletedTime(), "无法修复应写完工时间");
        assertEquals(30, unrepairable.getDowntimeMinutes(), "停机分钟应为完工-开始（30 分钟）");
        assertEquals("REPAIRING", assetInfoMapper.selectById(asset.getId()).getAssetStatus(),
                "无法修复后资产保持维修中等待报废");
        assertTrue(unrepairable.getSolutionDesc().contains("维修成本"), "无法修复原因应写入处理方案");
    }

    @Test
    @DisplayName("列表查询：资产名称模糊过滤与故障类型精确过滤生效")
    void selectRepairPage_shouldFilterByAssetNameAndFaultType()
    {
        AssetInfo asset = newAsset("EAM-REPAIR-IT-004", "IN_USE");
        AssetRepairCreateDTO create = createDto(asset.getId(), "轴承磨损");
        create.setFaultType("MECHANICAL");
        Long repairId = repairService.createRepair(create);

        AssetRepairRecord byName = new AssetRepairRecord();
        byName.setAssetName(asset.getAssetName());
        List<AssetRepairRecord> nameHits = repairService.selectRepairPage(new Page<>(1, 100), byName).getRecords();
        assertTrue(nameHits.stream().anyMatch(r -> r.getId().equals(repairId)), "资产名称过滤应命中本测试工单");
        assertTrue(nameHits.stream().allMatch(r -> r.getAssetName().contains(byName.getAssetName())),
                "资产名称模糊过滤应只返回匹配记录");

        AssetRepairRecord byType = new AssetRepairRecord();
        byType.setFaultType("MECHANICAL");
        List<AssetRepairRecord> typeHits = repairService.selectRepairPage(new Page<>(1, 100), byType).getRecords();
        assertTrue(typeHits.stream().anyMatch(r -> r.getId().equals(repairId)), "故障类型过滤应命中本测试工单");
        assertTrue(typeHits.stream().allMatch(r -> "MECHANICAL".equals(r.getFaultType())), "故障类型为精确过滤");
    }

    private AssetRepairCreateDTO createDto(Long assetId, String faultDesc)
    {
        AssetRepairCreateDTO dto = new AssetRepairCreateDTO();
        dto.setAssetId(assetId);
        dto.setFaultDesc(faultDesc);
        return dto;
    }
}
