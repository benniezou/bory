package com.bory.outsource.service;

import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;

/**
 * 委外统一放行处理器：需检判定与免检自动放行的唯一实现入口。
 * <p>同一事务内完成：库存状态转换 → 客供用料倒冲 → 行/工序进度 → 模具模次与寿命预警
 * → 加工费/材料扣款 → 质检记录收尾 → 订单状态刷新。任一步失败整单回滚。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface SubcontractPassProcessor
{
    /**
     * 执行放行。
     *
     * @param record   已落库的质检记录（PENDING 或 NOT_REQUIRED）
     * @param dto      判定数量/责任/处置
     * @param operator 操作人
     * @throws com.bory.common.exception.ServiceException 已判定（OS_QC_ALREADY_JUDGED）、
     *         数量不守恒、外协台账不足（OS_OUTSIDE_STOCK_SHORT，整单回滚）等
     */
    void release(OsQcRecord record, OsQcJudgeDTO dto, String operator);
}
