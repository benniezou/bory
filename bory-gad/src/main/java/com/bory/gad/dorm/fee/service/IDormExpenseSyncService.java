package com.bory.gad.dorm.fee.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncFailRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncLogQuery;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncReverseRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncSuccessRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncTriggerRequest;
import com.bory.gad.dorm.fee.vo.DormExpenseSyncCheckVO;
import com.bory.gad.dorm.fee.vo.DormExpenseSyncLogVO;

/**
 * GAD-06 批次6D 宿舍费用归集交接服务（gad_dormitory_expense_sync_log，07.6 #6 幂等交接）。
 *
 * <p>GAD-10 尚未落地：本服务只实现幂等交接协议（发起/重试/成功回写/失败回写/冲销/对账），
 * 不调用 GAD-10 服务、不生成财务凭证或付款、不直接写 GAD-10 数据。
 */
public interface IDormExpenseSyncService {

    IPage<DormExpenseSyncLogVO> page(DormExpenseSyncLogQuery query);

    DormExpenseSyncLogVO detail(Long companyId, Long id);

    /** 只读对账：核对账单 gad10_collect_status/gad10_expense_id 与交接记录 sync_status/target_record_id 一致性。 */
    DormExpenseSyncCheckVO check(Long companyId, Long billId);

    /** 发起归集：返回交接记录ID（既有 PENDING/FAILED 记录复用并 attempt+1，刷新载荷快照）。 */
    String trigger(DormExpenseSyncTriggerRequest request, String rawKey);

    /** 重试：仅 PENDING/FAILED 交接记录，sync_key 不变，attempt_count+1 并刷新载荷快照。 */
    void retry(Long companyId, Long id, String rawKey);

    /** 成功回写：写 target_record_id/result_message，联动账单 SYNCED + gad10_expense_id + gad10_synced_at。 */
    void markSuccess(Long companyId, Long id, DormExpenseSyncSuccessRequest request, String rawKey);

    /** 失败回写：写 FAILED 与结果说明，联动账单 FAILED，保留重试能力。 */
    void markFailed(Long companyId, Long id, DormExpenseSyncFailRequest request, String rawKey);

    /** 冲销：仅交接 SUCCESS 且账单 SYNCED → REVERSED，保留 gad10_expense_id/gad10_synced_at。 */
    void reverse(Long companyId, Long id, DormExpenseSyncReverseRequest request, String rawKey);
}
