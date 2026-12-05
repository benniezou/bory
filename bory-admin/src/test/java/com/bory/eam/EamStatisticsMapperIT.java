package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.vo.EamTrendPointVO;
import com.bory.eam.mapper.EamStatisticsMapper;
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

        List<Map<String, Object>> faultTypes = statisticsMapper.selectFaultTypeDistribution(null);
        assertNotNull(faultTypes);

        List<Map<String, Object>> workshops = statisticsMapper.selectWorkshopStatistics(null);
        assertNotNull(workshops);
        workshops.forEach(w -> assertTrue(w.containsKey("faultCount"), "应包含 faultCount 列"));

        List<Map<String, Object>> completion = statisticsMapper.selectMaintenanceCompletionByMonth("2025-01");
        assertNotNull(completion);

        Long downtime = statisticsMapper.sumDowntimeMinutes(null);
        assertNotNull(downtime, "停机分钟合计不应为 null（IFNULL 兜底）");

        Integer completed = statisticsMapper.countCompletedRepairs(null);
        assertNotNull(completed);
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
        assertNotNull(statisticsMapper.selectFaultTypeDistribution(beginTime));
        List<Map<String, Object>> workshops = statisticsMapper.selectWorkshopStatistics(beginTime);
        assertNotNull(workshops);
        assertFalse(workshops.isEmpty(), "至少包含本测试引入的设备所在分组");
        assertNotNull(statisticsMapper.sumDowntimeMinutes(beginTime));
        assertNotNull(statisticsMapper.countCompletedRepairs(beginTime));
    }
}
