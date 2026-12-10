package com.bory.pmc.mapper;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcMonitorAlert;
import com.bory.pmc.domain.PmcMonitorSnapshot;
import com.bory.pmc.domain.vo.PmcMonitorAlertVO;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import com.bory.pmc.domain.vo.PmcMonitorTrendVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 监控切片自有表 Mapper（pmc_monitor_snapshot / pmc_monitor_alert）。
 * <p>
 * 两张表一个走「整日替换」一个走「按业务键去重」，都没有继承 BaseEntity 的统一 CRUD 语义，
 * 所以不挂 BaseMapper，快照与预警的写语句全部显式落在 XML 里，列名可控（快照表没有
 * remark 列，实体也不继承 BaseEntity；预警表继承 BaseEntity，自定义查询必须把
 * create_time/update_time 显式别名成 gmtCreate/gmtModified）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcMonitorMapper
{
    /**
     * 删除指定日期的全部快照行（含全厂行与车间行）。快照幂等的依据：
     * 同日重跑先整日删除再重插，天然消灭旧值，不会与 uk_pmc_snapshot(snapshot_date, site_id) 冲突。
     */
    int deleteSnapshotByDate(@Param("snapshotDate") LocalDate snapshotDate);

    /**
     * 批量插入快照行。ID 由服务层雪花发号（IdWorker），与实体 IdType.ASSIGN_ID 同族。
     */
    int batchInsertSnapshot(@Param("list") List<PmcMonitorSnapshot> list);

    /**
     * 指定日期的全部快照行（全厂 + 分车间）。
     */
    List<PmcMonitorSnapshot> selectSnapshotByDate(@Param("snapshotDate") LocalDate snapshotDate);

    /**
     * 库里最新的快照日期；从未生成过快照返回 null。
     */
    LocalDate selectLatestSnapshotDate();

    /**
     * 起始日期以来指定 site 的快照序列（趋势曲线用，site_id=0 即全厂序列）。
     */
    List<PmcMonitorSnapshot> selectSnapshotRange(@Param("fromDate") LocalDate fromDate, @Param("siteId") Long siteId);

    /**
     * 全部未关闭（OPEN/ACKED）预警的关键字段。预警去重的依据：
     * 扫描前一次取回，服务层按 (alertType, bizType, bizId) 建索引，命中即不再生成新单。
     */
    List<PmcMonitorAlert> selectUnclosedAlerts();

    /**
     * 新预警落库（alert_status 恒为 OPEN；审计列由语句显式写库时钟）。
     */
    int insertAlert(PmcMonitorAlert alert);

    /**
     * 刷已存在 OPEN 预警的摘要（标题/明细/严重度），并发下若已被人确认或关闭则 0 行，不覆盖人工动作。
     */
    int refreshAlertDigest(@Param("id") Long id, @Param("alertTitle") String alertTitle,
            @Param("alertContent") String alertContent, @Param("severity") String severity,
            @Param("operator") String operator);

    /**
     * 确认预警：仅 OPEN → ACKED，写 ack_by/ack_time。
     */
    int ackAlert(@Param("id") Long id, @Param("operator") String operator);

    /**
     * 关闭预警：仅 OPEN/ACKED → CLOSED，写 close_by/close_time/handle_remark。
     */
    int closeAlert(@Param("id") Long id, @Param("operator") String operator, @Param("remark") String remark);

    /**
     * 按 ID 取未删除预警（含已关闭，服务层判断状态）。
     */
    PmcMonitorAlert selectAlertById(@Param("id") Long id);

    /**
     * 预警分页（类型/严重度/状态精确，单号/标题/物料模糊），新单在前。
     */
    IPage<PmcMonitorAlertVO> selectAlertPage(Page<PmcMonitorAlertVO> page, @Param("q") PmcMonitorAlert query,
            @Param("keyword") String keyword);

    /**
     * OPEN 预警按 (类型, 严重度) 计数，态势总览的一次聚合查询（禁 N+1 的替代形态）。
     */
    List<PmcMonitorOverviewVO.AlertStat> selectOpenAlertStats();

    /**
     * 起始日期以来每日新增预警数（趋势曲线的 alert 序列，无新增的日期不出行，服务层补零）。
     */
    List<PmcMonitorTrendVO> selectAlertDailyCounts(@Param("fromDate") LocalDate fromDate);
}
