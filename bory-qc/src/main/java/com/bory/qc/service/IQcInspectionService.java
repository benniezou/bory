package com.bory.qc.service;

import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qc.domain.QcInspLot;
import com.bory.qc.domain.dto.QcJudgeSubmitDTO;
import com.bory.qc.domain.dto.QcReceiptLotCommand;
import com.bory.qc.domain.vo.QcLotDetailVO;

/**
 * 检验批服务：收货建批、详情、判定放行、取消与统计
 * <p>
 * 判定与库存状态转换同事务完成，不引入 Outbox；
 * 建批幂等键 QC:LOT:&lt;收货单ID&gt;:&lt;收货明细ID&gt;，重复触发直接跳过。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public interface IQcInspectionService
{
    /**
     * 检验批分页列表
     */
    IPage<QcInspLot> selectLotPage(Page<QcInspLot> page, QcInspLot query);

    /**
     * 按来源收货单批量建批，返回实际新建的批次数（幂等命中的行跳过）
     */
    int createLotsFromReceipt(QcReceiptLotCommand command);

    /**
     * 检验批详情：主档 + 库存关联 + 基线项目/实测结果
     */
    QcLotDetailVO selectLotDetail(Long id);

    /**
     * 判定并放行：锁批 → 校验数量守恒 → 库存转换 → 实测结果 → NCR → 结单
     */
    void completeJudge(QcJudgeSubmitDTO dto, String operator);

    /**
     * 取消待检批：仅 PENDING/IN_PROGRESS 可取消，库存保持待检状态不动
     */
    void cancelLot(Long id, String operator);

    /**
     * 收货作废前取消该收货单下的未完成检验批；存在 COMPLETED 时拒绝作废
     */
    void cancelLotsForReceipt(Long receiptId, String operator);

    /**
     * 顶部统计：待检、检验中、今日放行、放行失败数量
     */
    Map<String, Object> selectStats();
}
