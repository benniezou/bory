package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.vo.EamTrendPointVO;
import com.bory.eam.mapper.EamStatisticsMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 统计聚合查询冒烟验证（T14）：全部查询在真实库执行，覆盖 null 与有值分支。
 *
 * @author bory
 * @date 2026-12-05
 */
class EamStatisticsMapperIT extends AbstractEamIT
{
    @Autowired private EamStatisticsMapper statisticsMapper;

    @Test
    @DisplayName("设备计数：总数与按状态可执行")
    void counts_shouldExecute()
    {
        Integer total = statisticsMapper.countEquipmentTotal();
        assertNotNull(total);

        Integer byStatus = statisticsMapper.countEquipmentByStatus("RUNNING");
        assertNotNull(byStatus);
        assertTrue(byStatus >= 0);

        Integer all = statisticsMapper.countEquipmentByStatus(null);
        assertNotNull(all, "status 为空应统计全部");
        assertTrue(all >= byStatus);
    }

    @Test
    @DisplayName("趋势/分布/停机聚合：beginTime 为空统计全量且可执行")
    void aggregations_withNullBeginTime_shouldExecute()
    {
        List<EamTrendPointVO> trend = statisticsMapper.selectMonthlyFaultTrend("2025-01");
        assertNotNull(trend);
        trend.forEach(p -> assertNotNull(p.getMonth()));

        List<Map<String, Object>> faultTypes = statisticsMapper.selectFaultTypeDistribution(null, null);
        assertNotNull(faultTypes);

        List<Map<String, Object>> workshops = statisticsMapper.selectWorkshopStatistics(null, null);
        assertNotNull(workshops);
        workshops.forEach(w -> assertTrue(w.containsKey("faultCount"), "应包含 faultCount 列"));

        List<Map<String, Object>> completion = statisticsMapper.selectMaintenanceCompletionByMonth("2025-01", null);
        assertNotNull(completion);

        Long downtime = statisticsMapper.sumDowntimeMinutes(null, null);
        assertNotNull(downtime, "停机分钟合计不应为 null（IFNULL 兜底）");

        Integer completed = statisticsMapper.countCompletedRepairs(null, null);
        assertNotNull(completed);

        Integer repairs = statisticsMapper.countRepairs(null, null);
        assertNotNull(repairs, "全量工单计数不应为 null");
    }

    @Test
    @DisplayName("统计聚合：带 beginTime 分支可执行，且新设备计入车间维度")
    void aggregations_withBeginTime_shouldExecute()
    {
        AssetInfo asset = newAsset("EAM-STAT-IT-001", "IN_USE");
        equipmentService.importEquipments(List.of(asset.getId()));
        EamEquipment equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        assertNotNull(equipment);

        LocalDateTime beginTime = LocalDateTime.now().minusDays(30);
        LocalDateTime endTime = LocalDateTime.now().plusDays(1);
        assertNotNull(statisticsMapper.selectFaultTypeDistribution(beginTime, endTime));
        List<Map<String, Object>> workshops = statisticsMapper.selectWorkshopStatistics(beginTime, endTime);
        assertNotNull(workshops);
        assertFalse(workshops.isEmpty(), "至少包含本测试引入的设备所在分组");
        assertNotNull(statisticsMapper.sumDowntimeMinutes(beginTime, endTime));
        assertNotNull(statisticsMapper.countCompletedRepairs(beginTime, endTime));
        assertNotNull(statisticsMapper.countRepairs(beginTime, endTime));
    }

    @Test
    @DisplayName("车间维度：维修中设备数按设备去重，不随维修单数量放大")
    void workshopStats_shouldDeDuplicateRepairingCount()
    {
        AssetInfo asset = newAsset("EAM-STAT-IT-002", "IN_USE");
        equipmentService.importEquipments(List.of(asset.getId()));
        EamEquipment equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        equipment.setWorkshop("IT车间-T14");
        equipment.setStatus("REPAIRING");
        equipmentMapper.updateById(equipment);

        insertRepair(asset, "IT-T14-R001");
        insertRepair(asset, "IT-T14-R002");

        Map<String, Object> group = statisticsMapper.selectWorkshopStatistics(null, null).stream()
                .filter(m -> "IT车间-T14".equals(m.get("workshop")))
                .findFirst().orElse(null);
        assertNotNull(group, "应存在 IT车间-T14 分组");
        assertEquals(1L, ((Number) group.get("equipCount")).longValue(), "车间设备数");
        assertEquals(2L, ((Number) group.get("faultCount")).longValue(), "维修单数");
        assertEquals(1L, ((Number) group.get("repairingCount")).longValue(),
                "维修中设备数按设备去重，不应随维修单数放大");
    }

    private void insertRepair(AssetInfo asset, String repairNo)
    {
        AssetRepairRecord repair = new AssetRepairRecord();
        repair.setCompanyId(1L);
        repair.setRepairNo(repairNo);
        repair.setAssetId(asset.getId());
        repair.setAssetCode(asset.getAssetCode());
        repair.setAssetName(asset.getAssetName());
        repair.setFaultDesc("统计测试故障");
        repair.setRepairStatus("PENDING");
        repair.setRepairCost(BigDecimal.ZERO);
        assetRepairRecordMapper.insert(repair);
    }
}
