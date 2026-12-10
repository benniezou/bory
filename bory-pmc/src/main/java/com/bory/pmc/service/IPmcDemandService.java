package com.bory.pmc.service;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcDemand;
import com.bory.pmc.domain.dto.PmcDemandSaveRequest;
import com.bory.pmc.domain.dto.PmcSalesLineQuery;
import com.bory.pmc.domain.vo.PmcDemandVO;
import com.bory.pmc.domain.vo.PmcProjectOptionVO;
import com.bory.pmc.domain.vo.PmcSalesOrderLineVO;

/**
 * PMC 需求池服务
 * <p>
 * 状态口径（与 DDL 注释一致）：本切片只拥有 DRAFT→OPEN（提交）、任意未终结→CLOSED（关闭）、
 * DRAFT→删除 三个迁移；PLANNING/PLANNED 由 MPS 侧写入，需求池只读展示，
 * 因此不提供通用改状态接口——否则计划中单据可被绕过 pegging 直接改状态。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcDemandService
{
    /**
     * 需求单分页：单号模糊，来源/状态/优先级精确，需求交期区间；
     * 记录带明细行数与数量合计（一次聚合回填），排序为状态、需求交期、优先级。
     */
    IPage<PmcDemandVO> selectDemandPage(Page<PmcDemand> page, String demandNo, String sourceType,
            String status, Integer priority, LocalDate requiredFrom, LocalDate requiredTo);

    /** 需求单详情：头 + 明细行 */
    PmcDemandVO selectDemandById(Long id);

    /** 新建需求单（PROJECT/MANUAL/FORECAST），返回新单ID；状态 DRAFT */
    Long createDemand(PmcDemandSaveRequest request, String operator);

    /** 修改需求单（仅 DRAFT/OPEN 且未进入计划）；SALES_ORDER 来源只允许改头字段 */
    void updateDemand(PmcDemandSaveRequest request, String operator);

    /** 提交待计划：DRAFT→OPEN */
    void submitDemand(Long id, String operator);

    /** 关闭：头与行置 CLOSED；任一明细行已被 MPS 分配则拒绝（须走计划变更） */
    void closeDemand(Long id, String operator);

    /** 删除（逻辑删）：仅 DRAFT，且行未被 pmc_mps_demand_rel 引用 */
    void deleteDemands(Long[] ids, String operator);

    /** 可导入的销售订单行分页（只读，走 PmcDemandSourceMapper） */
    IPage<PmcSalesOrderLineVO> selectImportableSalesLines(Page<PmcSalesOrderLineVO> page, PmcSalesLineQuery query);

    /** 项目下拉（只读，走 PmcDemandSourceMapper） */
    List<PmcProjectOptionVO> selectProjectOptions(String keyword);

    /** 从销售订单导入：一张销售订单生成一张 DRAFT 需求单；重复行跳过并计数 */
    PmcDemandVO.ImportResult importFromSalesLines(List<Long> lineIds, Integer priority, String remark,
            String operator);
}
