package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.MonthCloseQuery;
import com.bory.gad.purchase.dto.MonthCloseUpsertRequest;
import com.bory.gad.purchase.vo.MonthCloseSnapshotVO;
import com.bory.gad.purchase.vo.MonthCloseVO;

import java.util.List;

/**
 * 月度结账（GAD-02.1.8 §10）。
 *
 * <p>批次生命周期 PROVISIONAL → FINAL，重跑产新批次并把旧批次置 SUPERSEDED（不删）；
 * 反结账置 CANCELLED 并留 reopen_reason。已锁期间的业务写入由 {@link #assertPeriodWritable} 拦下。
 */
public interface MonthCloseService {

    IPage<MonthCloseVO> page(MonthCloseQuery query);

    MonthCloseVO detail(Long companyId, Long id);

    List<MonthCloseSnapshotVO> snapshots(Long companyId, Long id, String snapshotType);

    /** 生成 / 重跑结账批次与快照，旧的有效批次转 SUPERSEDED。@return 新批次主键 */
    String run(MonthCloseUpsertRequest request, String idempotencyKey);

    void submit(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 审核：approved=true 时批次转 FINAL（期间锁生效）。 */
    void review(MonthCloseUpsertRequest request, String idempotencyKey);

    /** 反结账：FINAL 批次转 CANCELLED，期间恢复可写，原因必填。 */
    void reopen(MonthCloseUpsertRequest request, String idempotencyKey);

    /** 取消未生效批次（DRAFT / SUBMITTED）。 */
    void cancel(MonthCloseUpsertRequest request, String idempotencyKey);

    /**
     * 服务端期间写锁：已预结 / 终结期间拒绝业务单据写入（裁决 5）。
     *
     * @param periodKey yyyyMM，null 时按当前月判定
     */
    void assertPeriodWritable(Long companyId, String periodKey);

    /** 已锁期间清单（报表标注数据口径用）。 */
    List<String> closedPeriods(Long companyId);
}
