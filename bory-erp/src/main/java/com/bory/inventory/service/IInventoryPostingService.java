package com.bory.inventory.service;

import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.*;

import java.math.BigDecimal;

/**
 * 库存台账过账服务：批次、余额、流水三表的唯一写入口
 * <p>
 * 采购收货单、仓库入库单、出库单、调拨单、盘点单与预占核销都通过本服务写入库存，
 * 保证「余额只能由流水推导」。幂等由两层保证：单据状态判断（上游）+
 * inv_transaction.idempotent_key 唯一键（库层）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface IInventoryPostingService
{
    /**
     * 执行一次入库过账（移动加权成本）。
     *
     * @param command 单据头 + 明细行（数量已换算为基本单位）
     * @return 实际写入的流水条数；重复提交时返回 0
     */
    int postInbound(InboundCommand command);

    /**
     * 执行一次出库过账：扣减在库/可用，可选择性核销关联预占。
     *
     * @return 实际写入的流水条数；重复提交时返回 0
     */
    int postOutbound(OutboundCommand command);

    /**
     * 执行一次调拨过账：同一事务内完成调出 OUT 与调入 IN。
     *
     * @return 实际写入的流水条数（每行两条）
     */
    int postTransfer(TransferCommand command);

    /**
     * 执行一次盘点调账：正差走盘盈 IN，负差走盘亏 OUT。
     *
     * @return 实际写入的流水条数；无差异或已过账时返回 0
     */
    int postCountAdjust(CountAdjustCommand command);

    /**
     * 执行一次 QC 库存状态转换：按行把余额从待检/冻结态转到可用/不合格/报废态。
     * <p>
     * 判定与放行同事务完成：源行扣减、目标行累加、成对写流水；
     * 同一 (检验单号, 动作标识, 行号, 目标状态) 重复提交时自动跳过。
     * 通道受控（BORY-12-0190）：状态配对必须命中合法矩阵与取值枚举；
     * 搬出 HOLD 的行合计须绑定冻结单核准的 QUALITY_RELEASE 事件且不超核准释放量。
     * </p>
     *
     * @return 实际处理的转换行数；重复提交或数量全为 0 时返回 0
     */
    int postQcStatusTransition(QcTransitionCommand command);

    /**
     * 按原入库流水逐行写红字 OUT，完成采购收货作废的库存冲销。
     * <p>等价于 {@code reverseInbound("PURCHASE_RECEIPT", docId, operator)}，行为固定不变。</p>
     *
     * @param docId    原采购收货单ID（inv_transaction.doc_id）
     * @param operator 操作人
     * @return 实际写入的红字流水条数；已冲销的行自动跳过
     */
    int reverseInbound(Long docId, String operator);

    /**
     * 按单据类型 + 单据ID定位原入库流水逐行写红字 OUT（0161 泛化）。
     * <p>
     * docType 只接受存在正向入库链路的单据类型（PURCHASE_RECEIPT / STOCK_RECEIPT），
     * 查询谓词强制绑定 (docType, docId) 双条件：不同单据类型共用数字ID，
     * 缺 docType 过滤会把另一类型的入库流水冲掉，属严重风险。
     * 守卫沿用入库红冲状态白名单 + 冻结拦截，红字成本按原始入库流水单价记账，
     * 幂等键 REVERSE:原流水号 保证重放不产生第二笔红字。
     * </p>
     *
     * @param docType  原单据类型（PURCHASE_RECEIPT/STOCK_RECEIPT）
     * @param docId    原单据ID（inv_transaction.doc_id）
     * @param operator 操作人
     * @return 实际写入的红字流水条数；已冲销的行自动跳过
     */
    int reverseInbound(String docType, Long docId, String operator);

    /**
     * 按原出库流水逐行写红字 IN，完成销售发货红冲的库存冲销。
     *
     * @param docId    原出库单ID（inv_transaction.doc_id，doc_type=STOCK_ISSUE）
     * @param operator 操作人
     * @return 实际写入的红字流水条数；已冲销的行自动跳过
     */
    int reverseOutbound(Long docId, String operator);

    /**
     * 恢复预占核销：红冲出库时把已核销数量退回预占，使订单可再次发货。
     *
     * @param reservationId 预占ID
     * @param qty           本次退回的核销数量
     * @param operator      操作人
     */
    void restoreReservation(Long reservationId, BigDecimal qty, String operator);

    /**
     * 建立库存预占：锁余额行并累加 reserved_qty，生成预占凭证。
     */
    InventoryReservation reserve(ReserveCommand command);

    /**
     * 释放预占：退回 reserved_qty 并置状态 RELEASED。
     */
    void releaseReservation(Long reservationId, String operator);

    /**
     * 某物料在指定仓库（null 表示全部仓库）的可用库存合计。
     */
    BigDecimal sumAvailable(Long materialId, Long warehouseSiteId);
}
