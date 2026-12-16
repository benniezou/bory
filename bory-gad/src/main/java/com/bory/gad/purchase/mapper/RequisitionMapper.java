package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.Requisition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 请购单 Mapper。
 *
 * <p>本切片状态动作用实体 {@code updateById}（@Version 乐观锁，归属在服务层按 company_id 校验）；
 * 这里的裸 SQL 全部带 company_id 谓词，供跨切片回写（任务/执行/入库线推进业务态）与
 * 取消/关闭守卫使用——请购业务态只由动作与回写推进，没有任何定时任务翻转状态（02.5.3.1 N1）。
 */
@Mapper
public interface RequisitionMapper extends BaseMapper<Requisition> {

    /** 主单在指定公司下的存在性（回写前的归属锚点，禁止无 company 谓词的定位）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_request WHERE id = #{id} AND company_id = #{companyId}"
            + " AND del_flag = '0'")
    long countInCompany(@Param("companyId") Long companyId, @Param("id") Long id);

    /**
     * 回写数量后的业务态推进白名单（02.5.3.2.1 REQ-T07~T11）：
     * 只允许 APPROVED→ORDERING→PARTIAL_RECEIVED→COMPLETED 方向，
     * 目标态由调用方按明细数量算好后传入；SUBMITTED 及终态不受影响。
     */
    @Update("UPDATE gad_purchase_request SET status = #{toStatus}, updated_at = NOW(3)"
            + " WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0'"
            + "   AND status IN ('APPROVED', 'ORDERING', 'PARTIAL_RECEIVED')"
            + "   AND #{toStatus} IN ('ORDERING', 'PARTIAL_RECEIVED', 'COMPLETED')")
    int advanceBusinessStatus(@Param("companyId") Long companyId, @Param("id") Long id,
                              @Param("toStatus") String toStatus);

    /** 明细是否已被下游引用（取消守卫 §7.1 / RQ-E05：已分派或已发生交易的不能整单取消）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " WHERE r.id = #{id} AND r.company_id = #{companyId}"
            + "   AND (l.assigned_qty > 0 OR l.ordered_qty > 0 OR l.purchased_qty > 0"
            + "        OR l.received_qty > 0 OR l.stocked_qty > 0 OR l.delivered_qty > 0)")
    long countTouchedLines(@Param("companyId") Long companyId, @Param("id") Long id);

    /** 未分派余额行数（关闭守卫 D06：仍有未分派且未取消的需求不允许关闭）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_request_line l"
            + " WHERE l.request_id = #{id} AND l.line_status <> 'CANCELLED'"
            + "   AND l.assigned_qty + l.cancelled_qty < l.requested_qty")
    long countUnassignedLines(@Param("id") Long id);

    /** 关联采购任务是否未完结（REQ-X08：有未处理采购任务不得直接关闭）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_task t"
            + " JOIN gad_purchase_request r ON r.id = t.request_id"
            + " WHERE r.id = #{id} AND r.company_id = #{companyId}"
            + "   AND t.status NOT IN ('COMPLETED', 'CLOSED', 'CANCELLED')")
    long countOpenTasks(@Param("companyId") Long companyId, @Param("id") Long id);
}
