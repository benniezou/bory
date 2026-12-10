package com.bory.pmc.mapper;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcDemand;
import com.bory.pmc.domain.PmcDemandLine;
import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.vo.PmcMpsPlanVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 主生产计划明细 Mapper
 * <p>
 * 行表本身的读写走 BaseMapper + Wrapper；本接口的自定义 SQL 只有两类：
 * <ol>
 * <li>净需求运算的输入读取——需求池表归需求切片，其 Mapper 由那边维护，MPS 需要的
 * 「join pmc_demand 过滤头状态 + 展望期」形状与需求池列表查询不同（要带优先级、只要有效行），
 * 在此单独定义只读 join，不去改别人的 Mapper；</li>
 * <li>行表的物理清理——见 {@link #deleteByPlanIds}。</li>
 * </ol>
 * </p>
 * <p>
 * 读需求侧一律用 PmcDemandLine / PmcDemand 实体承接，不复制同构 VO：
 * 这两张表的列口径由 DDL 与需求切片决定，多一份形状就多一处漂移点。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcMpsLineMapper extends BaseMapper<PmcMpsLine>
{
    /**
     * 净需求运算输入：展望期内可参与运算的需求明细行。
     * <p>
     * 只按「头状态不是 CLOSED/CANCELLED、行状态不是 CLOSED」过滤，
     * 展望期用 {@code required_date is null or between} 的写法放行空交期的行——
     * 缺物料/缺数量/缺交期的坏行要在服务层计数并报告（跳过了多少行是运算可信度的关键信息），
     * 若在 SQL 里直接过滤掉就统计不到。
     * </p>
     */
    List<PmcDemandLine> selectCalcDemandLines(@Param("horizonStart") LocalDate horizonStart,
            @Param("horizonEnd") LocalDate horizonEnd);

    /**
     * 需求头批量读（单号 + 优先级）：pegging 排序按「优先级升序 → 需求日期升序」，
     * 优先级是头属性，必须整批取回，不能逐行查。调用方保证单批 ≤ 500。
     */
    List<PmcDemand> selectDemandHeadersByIds(@Param("demandIds") List<Long> demandIds);

    /**
     * 需求明细行按ID批量读（行列表的 pegging 单号回填用）。调用方保证单批 ≤ 500。
     */
    List<PmcDemandLine> selectDemandLinesByIds(@Param("lineIds") List<Long> lineIds);

    /**
     * 计划级行汇总（行数、期间数、毛需求/可用供应/净需求/计划量合计），按 planIds 一次聚合回填列表。
     * 返回形状复用 {@link PmcMpsPlanVO}：plan_id 映射到 id，页面只取聚合字段。
     */
    List<PmcMpsPlanVO> selectPlanStats(@Param("planIds") List<Long> planIds);

    /**
     * 物理删除计划行。
     * <p>
     * 为什么不用 MyBatis-Plus 的逻辑删除：uk_pmc_mps_line 把 del_flag 算进唯一键，
     * 逻辑删除后所有历史行都带 del_flag='2'，同一「计划 + 物料 + 期间」第二次重算插入就会撞唯一键；
     * 而 pmc_mps_demand_rel 本就没有 del_flag（重算整批物理替换），留下逻辑删除的孤儿行也无人引用。
     * MPS 行是运算时点快照，快照作废即无保留价值，要审计请查需求池与库存流水。
     * </p>
     *
     * @param planIds    要清理的计划ID集合（非空，单批 ≤ 500）
     * @param lineStatus 仅删该状态的行；传 null 表示整计划清空（计划删除场景）
     */
    int deleteByPlanIds(@Param("planIds") List<Long> planIds, @Param("lineStatus") String lineStatus);
}
