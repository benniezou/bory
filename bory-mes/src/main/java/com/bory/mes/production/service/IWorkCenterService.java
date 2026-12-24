package com.bory.mes.production.service;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.WorkCenter;

/**
 * 工作中心主档 Service 接口（Q089 / BORY-12-0168）
 * <p>
 * 主档 CRUD 之外只暴露一个读取面：{@link #selectEnabledStdCapacity}，
 * 供 PMC 排程把「车间下启用工作中心的标准日产能合计」用作日历未维护日的兜底产能。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
public interface IWorkCenterService
{
    /** 状态：启用 */
    String STATUS_ENABLED = "ENABLED";

    /** 状态：停用 */
    String STATUS_DISABLED = "DISABLED";

    /**
     * 工作中心分页查询（编码/名称模糊，车间/状态/产线精确）
     */
    IPage<WorkCenter> selectWorkCenterPage(Page<WorkCenter> page, WorkCenter query);

    /**
     * 按ID查询工作中心详情
     */
    WorkCenter selectWorkCenterById(Long id);

    /**
     * 新建工作中心：编码由统一编码中心 WORK_CENTER 发号，状态缺省 ENABLED
     *
     * @return 发号后的工作中心（含编码与主键）
     */
    WorkCenter createWorkCenter(WorkCenter workCenter, String operator);

    /**
     * 修改工作中心主档（编码不可改；状态 ENABLED/DISABLED 在此维护）
     */
    void updateWorkCenter(WorkCenter workCenter, String operator);

    /**
     * 批量逻辑删除工作中心；被有效报工单引用即拒绝
     *
     * @return 删除行数
     */
    int deleteWorkCenterByIds(Long[] ids);

    /**
     * 车间的启用工作中心标准日产能合计（PMC 产能读取入口）。
     * 车间为空、无启用工作中心或合计非正返回 null（调用方走日历均值兜底）。
     */
    BigDecimal selectEnabledStdCapacity(Long workshopSiteId);

    /**
     * 车间列表的启用工作中心（下拉/概览用）
     */
    List<WorkCenter> selectEnabledBySiteIds(List<Long> siteIds);
}
