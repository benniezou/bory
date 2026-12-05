package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.AssetRepairRecord;
import com.bory.eam.domain.EamCalibrationRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.domain.vo.EamDashboardSummaryVO;
import com.bory.eam.domain.vo.EamEquipmentDetailVO;
import com.bory.eam.domain.vo.EamStatisticsSummaryVO;
import com.bory.eam.domain.vo.EamTrendPointVO;
import com.bory.eam.service.IEamCalibrationRecordService;
import com.bory.eam.service.IEamMaintenanceTaskService;
import com.bory.eam.service.IEamStatisticsService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
    @Autowired private IEamMaintenanceTaskService taskService;
    @Autowired private IEamCalibrationRecordService calibrationService;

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
        assertTrue(vo.getOverdueTasks().size() <= 10, "逾期保养列表最多返回 10 条");
        assertTrue(vo.getOverdueMaintenance() >= vo.getOverdueTasks().size(),
                "逾期保养 KPI 为真实总数，不应被列表 LIMIT 截断");
        assertNotNull(vo.getPendingRepairs());
        assertTrue(vo.getPendingRepairs().stream().anyMatch(r -> "SVC-T15-R001".equals(r.getRepairNo())),
                "待处理维修应包含本测试新建工单");
        assertNotNull(vo.getWorkshopStats());
        assertWorkshopStatsNumeric(vo.getWorkshopStats());
    }

    @Test
    @DisplayName("统计页汇总：全部工单口径、临期校准桶与增量可验证")
    void statisticsSummary_defaultRange_shouldAssemble()
    {
        EamStatisticsSummaryVO baseline = statisticsService.statisticsSummary(null, null);
        assertNotNull(baseline);
        assertNonNegative(baseline.getMttrMinutes());
        assertNonNegative(baseline.getMtbfHours());
        assertHealthyRate(baseline.getHealthyRate());

        // 新增 1 张已完成工单（停机 30 分钟）与 1 条临期台账（10 天后到期）
        AssetInfo asset = newAsset("EAM-SVC-IT-003", "IN_USE");
        EamEquipment equipment = equipmentFor(asset);
        insertCompletedRepair(asset, "SVC-T15-R003", 30);
        calibrationService.insertEamCalibrationRecord(newCalibration(equipment.getId()));

        EamStatisticsSummaryVO vo = statisticsService.statisticsSummary(null, null);
        assertEquals(baseline.getTotalFaults() + 1, vo.getTotalFaults(),
                "故障总数按报修时间统计全部工单，新增 1 张应 +1");
        assertEquals(baseline.getCompletedFaults() + 1, vo.getCompletedFaults(),
                "已完结工单数应 +1");
        assertEquals(baseline.getTotalDowntimeMinutes() + 30, vo.getTotalDowntimeMinutes(),
                "停机分钟合计应 +30");
        assertNotNull(vo.getFaultTypeDistribution());
        assertNotNull(vo.getWorkshopStats());
        assertNotNull(vo.getMaintenanceCompletion());
        assertNotNull(vo.getCalibrationDistribution());
        // 聚合行计数必须是数值类型：Long 会被全局序列化成字符串导致前端计算错误
        assertDistributionNumeric(vo.getFaultTypeDistribution());
        assertWorkshopStatsNumeric(vo.getWorkshopStats());
        assertCompletionNumeric(vo.getMaintenanceCompletion());
        for (Map<String, Object> item : vo.getCalibrationDistribution())
        {
            assertTrue(List.of("VALID", "EXPIRING_SOON", "EXPIRED").contains(item.get("name")),
                    "校准状态口径应为 VALID/EXPIRING_SOON/EXPIRED");
        }
        long expiringSoon = vo.getCalibrationDistribution().stream()
                .filter(m -> "EXPIRING_SOON".equals(m.get("name")))
                .mapToLong(m -> ((Number) m.get("value")).longValue())
                .sum();
        assertTrue(expiringSoon >= 1, "10 天后到期的台账应计入 EXPIRING_SOON 桶");
    }

    @Test
    @DisplayName("统计页汇总：endDate 对区间指标生效，开始日期晚于结束日期拒绝")
    void statisticsSummary_withExplicitRange_shouldRespectEndDate()
    {
        LocalDate pastEnd = LocalDate.now().minusDays(5);
        LocalDate pastBegin = pastEnd.minusDays(5);
        EamStatisticsSummaryVO pastBaseline = statisticsService.statisticsSummary(pastBegin, pastEnd);

        // 今天发生的工单不应计入过去区间
        AssetInfo asset = newAsset("EAM-SVC-IT-004", "IN_USE");
        insertCompletedRepair(asset, "SVC-T15-R004", 20);
        EamStatisticsSummaryVO past = statisticsService.statisticsSummary(pastBegin, pastEnd);
        assertEquals(pastBaseline.getTotalFaults(), past.getTotalFaults(),
                "endDate 之后发生的工单不应计入故障总数");

        // 含今天的区间应计入新工单
        EamStatisticsSummaryVO currentBaseline = statisticsService
                .statisticsSummary(LocalDate.now().minusDays(1), LocalDate.now());
        insertCompletedRepair(asset, "SVC-T15-R005", 10);
        EamStatisticsSummaryVO current = statisticsService
                .statisticsSummary(LocalDate.now().minusDays(1), LocalDate.now());
        assertEquals(currentBaseline.getTotalFaults() + 1, current.getTotalFaults(),
                "含今天区间应计入新工单");
        assertEquals(currentBaseline.getTotalDowntimeMinutes() + 10, current.getTotalDowntimeMinutes(),
                "停机分钟应计入含今天区间");
        assertNotNull(current.getMaintenanceCompletion());
        assertNonNegative(current.getMttrMinutes());

        assertThrows(ServiceException.class,
                () -> statisticsService.statisticsSummary(LocalDate.now(), LocalDate.now().minusDays(1)),
                "开始日期晚于结束日期应拒绝");
    }

    @Test
    @DisplayName("设备详情：关联最近维修/保养/校准列表")
    void detail_shouldIncludeRecentBusinessRecords()
    {
        AssetInfo asset = newAsset("EAM-SVC-IT-002", "IN_USE");
        EamEquipment equipment = equipmentFor(asset);
        insertRepair(asset, "SVC-T15-R002");
        EamMaintenanceTask task = newTask(equipment.getId(), LocalDate.now().plusDays(3));
        taskService.insertEamMaintenanceTask(task);
        EamCalibrationRecord calibration = newCalibration(equipment.getId());
        calibrationService.insertEamCalibrationRecord(calibration);

        EamEquipmentDetailVO detail = equipmentService.selectEamEquipmentDetail(equipment.getId());
        assertNotNull(detail);
        assertNotNull(detail.getRecentRepairs());
        assertTrue(detail.getRecentRepairs().stream().anyMatch(r -> "SVC-T15-R002".equals(r.getRepairNo())),
                "最近维修应包含本测试新建工单");
        assertTrue(detail.getRecentRepairs().size() <= 5, "最近维修最多 5 条");
        assertNotNull(detail.getRecentMaintenances());
        assertTrue(detail.getRecentMaintenances().stream().anyMatch(t -> task.getTaskNo().equals(t.getTaskNo())),
                "最近保养应包含本测试新建任务");
        assertTrue(detail.getRecentMaintenances().size() <= 5);
        assertNotNull(detail.getRecentCalibrations());
        assertTrue(detail.getRecentCalibrations().stream().anyMatch(c -> calibration.getCertNo().equals(c.getCertNo())),
                "最近校准应包含本测试新建台账");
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

    private void insertCompletedRepair(AssetInfo asset, String repairNo, int downtimeMinutes)
    {
        AssetRepairRecord repair = new AssetRepairRecord();
        repair.setCompanyId(1L);
        repair.setRepairNo(repairNo);
        repair.setAssetId(asset.getId());
        repair.setAssetCode(asset.getAssetCode());
        repair.setAssetName(asset.getAssetName());
        repair.setFaultDesc("统计服务测试故障");
        repair.setRepairStatus("COMPLETED");
        repair.setRepairCost(BigDecimal.ZERO);
        repair.setDowntimeMinutes(downtimeMinutes);
        repair.setCompletedTime(LocalDateTime.now());
        assetRepairRecordMapper.insert(repair);
    }

    private EamMaintenanceTask newTask(Long equipId, LocalDate planDate)
    {
        EamMaintenanceTask task = new EamMaintenanceTask();
        task.setEquipId(equipId);
        task.setLevel("LEVEL_1");
        task.setPlanDate(planDate);
        task.setExecutor("T15测试");
        return task;
    }

    /** 上次校准日取今天-12月+10天，到期日约等于今天+10天（落入 EXPIRING_SOON） */
    private EamCalibrationRecord newCalibration(Long equipId)
    {
        EamCalibrationRecord record = new EamCalibrationRecord();
        record.setEquipId(equipId);
        record.setCertNo("T15-CERT-" + equipId);
        record.setLastCalDate(LocalDate.now().minusMonths(12).plusDays(10));
        record.setCalibrationCycleMonths(12);
        return record;
    }

    private void assertHealthyRate(BigDecimal rate)
    {
        assertNotNull(rate);
        assertTrue(rate.compareTo(BigDecimal.ZERO) >= 0, "健康率不应为负");
        assertTrue(rate.compareTo(BigDecimal.valueOf(100)) <= 0, "健康率不应超过 100");
    }

    /** 车间统计行：计数列必须已归一为 Integer（Long 经全局序列化会变字符串） */
    private void assertWorkshopStatsNumeric(List<Map<String, Object>> rows)
    {
        for (Map<String, Object> row : rows)
        {
            assertTrue(row.get("equipCount") instanceof Integer, "equipCount 应为 Integer，实际: " + row.get("equipCount"));
            assertTrue(row.get("faultCount") instanceof Integer, "faultCount 应为 Integer，实际: " + row.get("faultCount"));
            assertTrue(row.get("repairingCount") instanceof Integer, "repairingCount 应为 Integer，实际: " + row.get("repairingCount"));
            assertTrue(row.get("downtimeMinutes") instanceof Number, "downtimeMinutes 应为数值");
        }
    }

    /** 故障分布行：value 计数必须已归一为 Integer */
    private void assertDistributionNumeric(List<Map<String, Object>> rows)
    {
        for (Map<String, Object> row : rows)
        {
            assertTrue(row.get("value") instanceof Integer, "分布计数应为 Integer，实际: " + row.get("value"));
        }
    }

    /** 保养完成率行：total 为 COUNT 已归一为 Integer；completed 为 SUM 结果（BigDecimal），只要是数值即可 */
    private void assertCompletionNumeric(List<Map<String, Object>> rows)
    {
        for (Map<String, Object> row : rows)
        {
            assertTrue(row.get("total") instanceof Integer, "total 应为 Integer，实际: " + row.get("total"));
            assertTrue(row.get("completed") instanceof Number, "completed 应为数值");
        }
    }

    private void assertNonNegative(BigDecimal value)
    {
        assertNotNull(value);
        assertFalse(value.compareTo(BigDecimal.ZERO) < 0, "统计值不应为负");
    }
}
