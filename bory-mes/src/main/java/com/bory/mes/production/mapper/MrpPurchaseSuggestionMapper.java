package com.bory.mes.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.MrpPurchaseSuggestion;
import com.bory.mes.production.domain.vo.MaterialQtySumVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * MRP 采购建议 Mapper
 * <p>
 * 忽略建议先锁行再判状态，避免与全量运算并发写状态；
 * 未消化建议量一次性按物料汇总（供净需求扣减），不在循环里逐物料查。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface MrpPurchaseSuggestionMapper extends BaseMapper<MrpPurchaseSuggestion>
{
    /**
     * 按ID锁定建议行。
     */
    MrpPurchaseSuggestion selectByIdForUpdate(@Param("id") Long id);

    /**
     * 已占用（尚未消化）的建议量按物料汇总，含两类：
     * <ul>
     * <li>OPEN：还没处理的建议，重跑只补差额，不重复建单</li>
     * <li>CONVERTED 且采购申请还在：已转成草稿/已审批申请，供应已在途；
     * 申请被删除后缺口自动重新浮现，故这里只认 del_flag='0' 的申请</li>
     * </ul>
     */
    List<MaterialQtySumVO> selectClaimedQtyByMaterial();

    /**
     * 当前单号前缀下已使用的最大流水（含历史逻辑删除行：逻辑删除不释放唯一键），
     * 用于取号前抬升序列下界（BORY-12-0119）。
     */
    Long selectMaxSuggestionSerial(@Param("prefix") String prefix);
}
