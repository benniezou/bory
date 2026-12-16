package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.dto.SalesLineQuery;
import com.bory.pmc.domain.vo.ProjectOptionVO;
import com.bory.pmc.domain.vo.SalesOrderLineVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 需求来源只读查询 Mapper（跨模块读表）
 * <p>
 * 需求池的四类来源里，只有销售订单是可「勾选导入」的结构化来源，
 * 项目/手工/预测都由计划员在需求单上直接录入，因此这里只提供销售行查询
 * 与项目下拉选项，不提供预测表读取（库里暂无预测单据表）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface DemandSourceMapper
{
    /**
     * 可导入需求池的销售订单行：已审核或部分发货的订单 + 未关闭的明细行 + 净待交付量 &gt; 0。
     * <p>
     * 状态白名单取自字典 erp_so_status / erp_so_line_status：
     * DRAFT 未生效不进计划，COMPLETED/CANCELLED 与 CLOSED/CANCELLED 行已无交付义务。
     * </p>
     */
    IPage<SalesOrderLineVO> selectImportableSalesOrderLines(Page<SalesOrderLineVO> page,
            @Param("q") SalesLineQuery query);

    /**
     * 销售订单行按ID取回（导入落库时二次校验，防止前端传入已关闭或越权的行）。
     */
    List<SalesOrderLineVO> selectSalesOrderLinesByIds(@Param("lineIds") List<Long> lineIds);

    /**
     * 项目下拉选项：未删除的项目，按项目编号排序。
     */
    List<ProjectOptionVO> selectProjectOptions(@Param("keyword") String keyword);
}
