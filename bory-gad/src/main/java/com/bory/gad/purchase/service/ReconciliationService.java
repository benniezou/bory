package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.ReconciliationDiffUpsertRequest;
import com.bory.gad.purchase.vo.ReconciliationDiffVO;

import java.util.List;

/**
 * 对账差异（GAD-02.1.8 §11）。
 *
 * <p>差异逐期滚动：月结时未关闭差异 carry_periods + 1、current_period_key 推进；
 * 连续超过 3 期未结自动升级并生成异常工单（sourceType = RECONCILIATION_DIFF）。
 */
public interface ReconciliationService {

    IPage<ReconciliationDiffVO> page(Long companyId, String periodKey, String currentPeriodKey, String status,
                                     String diffType, Integer overdueOnly, long pageNum, long pageSize);

    ReconciliationDiffVO detail(Long companyId, Long id);

    /** 差异登记（手工或月结比对产出）。@return 差异主键 */
    String register(ReconciliationDiffUpsertRequest request, String idempotencyKey);

    /** 更正左右口径 / 维度 / 责任人；已关闭差异不可改。 */
    void update(ReconciliationDiffUpsertRequest request, String idempotencyKey);

    /** 转处理中（OPEN / CARRY_FORWARD → PROCESSING）。 */
    void startProcess(ReconciliationDiffUpsertRequest request, String idempotencyKey);

    /** 关闭：关闭原因必填（AC8-E08）。 */
    void close(ReconciliationDiffUpsertRequest request, String idempotencyKey);

    /** 结转清单：某期间之前仍未结的差异。 */
    List<ReconciliationDiffVO> carryList(Long companyId, String periodKey);

    /**
     * 期间结转（月结编排内调用，同一事务）：未结差异滚动到下一期，超阈值升级并生成异常工单。
     *
     * @return 结转条数
     */
    int rollForward(Long companyId, String periodKey);
}
