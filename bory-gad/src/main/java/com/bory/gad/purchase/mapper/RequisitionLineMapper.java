package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.RequisitionLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

/**
 * 请购明细 Mapper。
 *
 * <p>本表无 company_id 列，跨切片回写一律经 {@code JOIN gad_purchase_request}
 * 带 company_id 谓词（brief §5：裸 SQL 且必带 company_id），返回 0 行即视为归属不符或并发越限。
 *
 * <p>请购切片只写 requested / cancelled；assigned、ordered、purchased、received、stocked、
 * delivered 由任务 / 执行 / 验收 / 入库切片调用下列回写方法，数量链约束在 WHERE 里兜底（02.1.3 §9.1）。
 */
@Mapper
public interface RequisitionLineMapper extends BaseMapper<RequisitionLine> {

    @Select("SELECT * FROM gad_purchase_request_line WHERE request_id = #{requestId} ORDER BY line_no ASC")
    List<RequisitionLine> selectByRequest(@Param("requestId") Long requestId);

    /**
     * 分派量回写（任务线调用）：0 ≤ 已分派+增量 ≤ 审核量−已取消（§4.1，按 detail_id 不并池，F3）。
     * 支持负增量（任务取消回退），结果不得为负。
     */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.assigned_qty = l.assigned_qty + #{delta}, l.updated_at = NOW(3)"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.id = #{lineId} AND l.line_status <> 'CANCELLED'"
            + "   AND l.assigned_qty + #{delta} >= 0"
            + "   AND l.assigned_qty + #{delta} + l.cancelled_qty <= COALESCE(l.approved_qty, l.requested_qty)")
    int addAssignedQty(@Param("companyId") Long companyId, @Param("requestId") Long requestId,
                       @Param("lineId") Long lineId, @Param("delta") BigDecimal delta);

    /** 下单量回写（执行线调用）：上限为请购量−已取消量。 */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.ordered_qty = l.ordered_qty + #{delta}, l.updated_at = NOW(3)"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.id = #{lineId}"
            + "   AND l.ordered_qty + #{delta} >= 0"
            + "   AND l.ordered_qty + #{delta} <= l.requested_qty - l.cancelled_qty")
    int addOrderedQty(@Param("companyId") Long companyId, @Param("requestId") Long requestId,
                      @Param("lineId") Long lineId, @Param("delta") BigDecimal delta);

    /** 已采购量回写（仅已确认执行，执行线调用）：上限为请购量−已取消量（超收不计入 purchased，02.5.3.1）。 */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.purchased_qty = l.purchased_qty + #{delta}, l.updated_at = NOW(3)"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.id = #{lineId}"
            + "   AND l.purchased_qty + #{delta} >= 0"
            + "   AND l.purchased_qty + #{delta} <= l.requested_qty - l.cancelled_qty")
    int addPurchasedQty(@Param("companyId") Long companyId, @Param("requestId") Long requestId,
                        @Param("lineId") Long lineId, @Param("delta") BigDecimal delta);

    /** 已验收数量回写（验收线调用）。delivery_progress 只由入库/直交量驱动，此处不动。 */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.received_qty = l.received_qty + #{delta}, l.updated_at = NOW(3)"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.id = #{lineId} AND l.received_qty + #{delta} >= 0")
    int addReceivedQty(@Param("companyId") Long companyId, @Param("requestId") Long requestId,
                       @Param("lineId") Long lineId, @Param("delta") BigDecimal delta);

    /** 已入库量回写（入库线调用）：stocked ≤ 已验收（§9.1 第三层）。SET 左到右求值，CASE 里引用的是更新后的新值。 */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.stocked_qty = l.stocked_qty + #{delta}, l.updated_at = NOW(3),"
            + "     l.delivery_progress = CASE"
            + "        WHEN l.stocked_qty + l.delivered_qty >= l.requested_qty - l.cancelled_qty"
            + "             AND l.requested_qty - l.cancelled_qty > 0 THEN 'FULL'"
            + "        WHEN l.stocked_qty + l.delivered_qty > 0 THEN 'PARTIAL' ELSE 'NONE' END"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.id = #{lineId} AND l.stocked_qty + #{delta} >= 0"
            + "   AND l.stocked_qty + #{delta} <= l.received_qty")
    int addStockedQty(@Param("companyId") Long companyId, @Param("requestId") Long requestId,
                      @Param("lineId") Long lineId, @Param("delta") BigDecimal delta);

    /** 直接交付量回写（直交场景，执行/验收线调用）。 */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.delivered_qty = l.delivered_qty + #{delta}, l.updated_at = NOW(3),"
            + "     l.delivery_progress = CASE"
            + "        WHEN l.stocked_qty + l.delivered_qty >= l.requested_qty - l.cancelled_qty"
            + "             AND l.requested_qty - l.cancelled_qty > 0 THEN 'FULL'"
            + "        WHEN l.stocked_qty + l.delivered_qty > 0 THEN 'PARTIAL' ELSE 'NONE' END"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.id = #{lineId} AND l.delivered_qty + #{delta} >= 0"
            + "   AND l.delivered_qty + #{delta} <= l.requested_qty - l.cancelled_qty")
    int addDeliveredQty(@Param("companyId") Long companyId, @Param("requestId") Long requestId,
                        @Param("lineId") Long lineId, @Param("delta") BigDecimal delta);

    /** 审核通过时批准量落定：默认批准=请购（C-189 审核砍量文档未定，本实现不做砍量）。 */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.approved_qty = l.requested_qty, l.updated_at = NOW(3)"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.approved_qty IS NULL")
    int applyApprovedQty(@Param("companyId") Long companyId, @Param("requestId") Long requestId);

    /**
     * 整单取消写 cancelled 链（本切片动作，D03：已采购量不得取消——调用前已保证无 touched 行）。
     * 仅未被下游占用的行置 cancelled=requested 并关闭行状态。
     */
    @Update("UPDATE gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.cancelled_qty = l.requested_qty, l.line_status = 'CANCELLED', l.updated_at = NOW(3)"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.assigned_qty = 0 AND l.ordered_qty = 0 AND l.purchased_qty = 0"
            + "   AND l.received_qty = 0 AND l.stocked_qty = 0 AND l.delivered_qty = 0")
    int cancelAllLines(@Param("companyId") Long companyId, @Param("requestId") Long requestId);

    /** 提交闸门（02.1.1 D04 / RQ-E01/E02）：列出物品非 ACTIVE 的明细行与物品名。 */
    @Select("SELECT l.line_no AS lineNo, l.item_name_snapshot AS itemName,"
            + "       i.status AS itemStatus, i.confirm_status AS confirmStatus"
            + " FROM gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " JOIN gad_item i ON i.id = l.item_id"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND i.status <> 'ACTIVE' ORDER BY l.line_no ASC")
    List<LineItemGateRow> selectNotActiveGateRows(@Param("companyId") Long companyId,
                                                  @Param("requestId") Long requestId);

    /**
     * 提交闸门（02.1.3 G1/RQ-E08）：列出交付地点缺失的明细行号。
     *
     * <p>地点有效性沿用仓库既有端口 {@code OfficeSiteLocationGateway}（同模块，
     * 地点主档适配器校验），本 SQL 只裁决"每行必填"，避免两套取数口径。
     */
    @Select("SELECT l.line_no FROM gad_purchase_request_line l"
            + " JOIN gad_purchase_request r ON r.id = l.request_id"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.line_status <> 'CANCELLED' AND l.delivery_location_id IS NULL"
            + " ORDER BY l.line_no ASC")
    List<Integer> selectMissingDeliveryLocationLineNos(@Param("companyId") Long companyId,
                                                       @Param("requestId") Long requestId);

    /** 提交闸门行投影（不建 VO 文件：仅作错误文案数据源）。 */
    class LineItemGateRow {

        private Integer lineNo;

        private String itemName;

        private String itemStatus;

        private String confirmStatus;

        public Integer getLineNo() { return lineNo; }
        public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
        public String getItemName() { return itemName; }
        public void setItemName(String itemName) { this.itemName = itemName; }
        public String getItemStatus() { return itemStatus; }
        public void setItemStatus(String itemStatus) { this.itemStatus = itemStatus; }
        public String getConfirmStatus() { return confirmStatus; }
        public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    }
}
