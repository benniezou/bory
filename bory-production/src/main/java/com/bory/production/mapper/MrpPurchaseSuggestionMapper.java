package com.bory.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.MrpPurchaseSuggestion;
import com.bory.production.domain.vo.MaterialQtySumVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Select("select * from mrp_purchase_suggestion where id = #{id} and del_flag = '0' for update")
    MrpPurchaseSuggestion selectByIdForUpdate(@Param("id") Long id);

    /**
     * 已占用（尚未消化）的建议量按物料汇总，含两类：
     * <ul>
     * <li>OPEN：还没处理的建议，重跑只补差额，不重复建单</li>
     * <li>CONVERTED 且采购申请还在：已转成草稿/已审批申请，供应已在途；
     * 申请被删除后缺口自动重新浮现，故这里只认 del_flag='0' 的申请</li>
     * </ul>
     */
    @Select("select s.material_id as materialId, coalesce(sum(s.shortage_qty), 0) as qty "
            + "from mrp_purchase_suggestion s "
            + "left join purchase_requisition r on r.id = s.requisition_id and r.del_flag = '0' "
            + "where s.del_flag = '0' and (s.status = 'OPEN' or (s.status = 'CONVERTED' and r.id is not null)) "
            + "group by s.material_id")
    List<MaterialQtySumVO> selectClaimedQtyByMaterial();
}
