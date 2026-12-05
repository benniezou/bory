package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.vo.EamDashboardSummaryVO;
import com.bory.eam.domain.vo.EamEquipmentDetailVO;
import com.bory.eam.domain.vo.EamStatisticsSummaryVO;
import com.bory.eam.domain.vo.EamTrendPointVO;
import com.bory.eam.service.IEamStatisticsService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 统计服务冒烟验证（T15）：工作台汇总、统计页汇总与设备详情关联业务列表。
 *
 * @author bory
 * @date 2026-12-05
 */
class EamStatisticsServiceIT extends AbstractEamIT
{
    @Autowired private IEamStatisticsService statisticsService;

    @Test
    @DisplayName("工作台汇总：趋势补齐 6 个月、健康率区间、待处理维修可见")
    void dashboardSummary_shouldAssemble()
    {
        AssetInfo asset = newAsset("EAM-SVC-IT-001", "IN_USE");
        EamEquipment equipment = equipmentFor(asset);
        equipment.setWorkshop("服务层IT车间");
        equipment.setStatus("REPAIRING");
        equipmentMapper.updateById(equipment);
        insertRepair(asset, "SVC-T15-R001");

        EamDashboardSummaryVO vo = statisticsService.dashboardSummary();
        assertNotNull(vo);
        assertTrue(vo.getTotal() >= 1, "设备总数应包含本测试引入的设备");
        assertTrue(vo.getRepairing() >= 1, "本测试设备置为维修中");
        assertHealthyRate(vo.getHealthyRate());
        assertNonNegative(vo.getMttrMinutes());
        assertNonNegative(vo.getMtbfHours());

        List<EamTrendPointVO> trend = vo.getTrend();
        assertNotNull(trend);
        assertEquals(6, trend.size(), "工作台趋势固定补齐 6 个月");
        DateTimeFormatter monthFormat = DateTimeFormatter.ofPattern("yyyy-MM");
        LocalDate cursor = LocalDate.now().minusMonths(5);
        for (EamTrendPointVO point : trend)
        {
            assertEquals(cursor.format(monthFormat), point.getMonth(), "趋势月份应连续");
            assertNotNull(point.getFaultCount());
            cursor = cursor.plusMonths(1);
        }

        assertTrue(vo.getCalibrationWarning() >= 0);
        assertNotNull(vo.getOverdueTasks());
        assertTrue(vo.getOverdueTasks().size() <= 10, "逾期保养最多返回 10 条");
        assertEquals(vo.getOverdueTasks().size(), vo.getOverdueMaintenance());
        assertNotNull(vo.getPendingRepairs());
        assertTrue(vo.getPendingRepairs().stream().anyMatch(r -> "SVC-T15-R001".equals(r.getRepairNo())),
                "待处理维修应包含本测试新建工单");
        assertNotNull(vo.getWorkshopStats());
    }

    @Test
    @DisplayName("统计页汇总：默认区间可执行且分布非空")
    void statisticsSummary_defaultRange_shouldAssemble()
    {
        EamStatisticsSummaryVO vo = statisticsService.statisticsSummary(null, null);
        assertNotNull(vo);
        assertTrue(vo.getTotalFaults() >= 0);
        assertTrue(vo.getTotalDowntimeMinutes() >= 0);
        assertNonNegative(vo.getMttrMinutes());
        assertNonNegative(vo.getMtbfHours());
        assertHealthyRate(vo.getHealthyRate());
        assertNotNull(vo.getFaultTypeDistribution());
        assertNotNull(vo.getWorkshopStats());
        assertNotNull(vo.getMaintenanceCompletion());
        assertNotNull(vo.getCalibrationDistribution());
        for (Map<String, Object> item : vo.getCalibrationDistribution())
        {
            assertTrue(List.of("VALID", "EXPIRING_SOON", "EXPIRED").contains(item.get("name")),
                    "校准状态口径应为 VALID/EXPIRING_SOON/EXPIRED");
        }
    }

    @Test
    @DisplayName("统计页汇总：显式日期区间可执行")
    void statisticsSummary_withExplicitRange_shouldAssemble()
    {
        EamStatisticsSummaryVO vo = statisticsService.statisticsSummary(
                LocalDate.now().minusDays(30), LocalDate.now());
        assertNotNull(vo);
        assertNotNull(vo.getFaultTypeDistribution());
        assertNotNull(vo.getWorkshopStats());
        assertNotNull(vo.getMaintenanceCompletion());
        assertNotNull(vo.getCalibrationDistribution());
        assertNonNegative(vo.getMttrMinutes());
    }

    @Test
    @DisplayName("设备详情：关联最近维修/保养/校准列表")
    void detail_shouldIncludeRecentBusinessRecords()
    {
        AssetInfo asset = newAsset("EAM-SVC-IT-002", "IN_USE");
        EamEquipment equipment = equipmentFor(asset);
        insertRepair(asset, "SVC-T15-R002");

        EamEquipmentDetailVO detail = equipmentService.selectEamEquipmentDetail(equipment.getId());
        assertNotNull(detail);
        assertNotNull(detail.getRecentRepairs());
        assertTrue(detail.getRecentRepairs().stream().anyMatch(r -> "SVC-T15-R002".equals(r.getRepairNo())),
                "最近维修应包含本测试新建工单");
        assertTrue(detail.getRecentRepairs().size() <= 5, "最近维修最多 5 条");
        assertNotNull(detail.getRecentMaintenances());
        assertTrue(detail.getRecentMaintenances().size() <= 5);
        assertNotNull(detail.getRecentCalibrations());
        assertTrue(detail.getRecentCalibrations().size() <= 5);
    }

    private EamEquipment equipmentFor(AssetInfo asset)
    {
        equipmentService.importEquipments(List.of(asset.getId()));
        EamEquipment equipment = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        assertNotNull(equipment, "资产应已引入为设备");
        return equipment;
    }

    private void insertRepair(AssetInfo asset, String repairNo)
    {
        AssetRepairRecord repair = new AssetRepairRecord();
        repair.setCompanyId(1L);
        repair.setRepairNo(repairNo);
        repair.setAssetId(asset.getId());
        repair.setAssetCode(asset.getAssetCode());
        repair.setAssetName(asset.getAssetName());
        repair.setFaultDesc("统计服务测试故障");
        repair.setRepairStatus("PENDING");
        repair.setRepairCost(BigDecimal.ZERO);
        assetRepairRecordMapper.insert(repair);
    }

    private void assertHealthyRate(BigDecimal rate)
    {
        assertNotNull(rate);
        assertTrue(rate.compareTo(BigDecimal.ZERO) >= 0, "健康率不应为负");
        assertTrue(rate.compareTo(BigDecimal.valueOf(100)) <= 0, "健康率不应超过 100");
    }

    private void assertNonNegative(BigDecimal value)
    {
        assertNotNull(value);
        assertFalse(value.compareTo(BigDecimal.ZERO) < 0, "统计值不应为负");
    }
}
