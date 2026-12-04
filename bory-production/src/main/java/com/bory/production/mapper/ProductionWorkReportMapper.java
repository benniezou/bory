package com.bory.production.mapper;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.ProductionWorkReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 工序报工 Mapper
 * <p>
 * 报工记录只追加不修改，因此不需要行锁；汇总口径与工单主档的 completed_qty / scrap_qty
 * 允许存在差异（主档数量是完工入库的事实数，报工数量是工序过程数），
 * 本方法仅供详情页提示「已报工但尚未入库」的量。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface ProductionWorkReportMapper extends BaseMapper<ProductionWorkReport>
{
    /**
     * 某工单累计报工合格数量。
     */
    @Select("select coalesce(sum(qualified_qty), 0) from production_work_report "
            + "where mo_id = #{moId} and del_flag = '0'")
    BigDecimal sumQualifiedQty(@Param("moId") Long moId);

    /**
     * 某工单累计报工报废数量。
     */
    @Select("select coalesce(sum(scrap_qty), 0) from production_work_report "
            + "where mo_id = #{moId} and del_flag = '0'")
    BigDecimal sumScrapQty(@Param("moId") Long moId);
}
