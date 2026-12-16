package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.ExceptionActionRequest;
import com.bory.gad.purchase.dto.ExceptionQuery;
import com.bory.gad.purchase.dto.ExceptionUpsertRequest;
import com.bory.gad.purchase.vo.ExceptionVO;

import java.util.List;

/**
 * 异常工单（GAD-02.1.10 §6~§7）。
 *
 * <p>主链 OPEN → ASSIGNED → PROCESSING → RESOLVED / PENDING_REVIEW → CLOSED，含 RETURNED 退回；
 * 重开是动作（reopen_count 累加），不是常驻状态；每个动作都写 gad_exception_action + 状态日志。
 */
public interface ExceptionService {

    IPage<ExceptionVO> page(ExceptionQuery query);

    ExceptionVO detail(Long companyId, Long id);

    /** 新建工单。@return 工单主键 */
    String create(ExceptionUpsertRequest request, String idempotencyKey);

    /** 更正登记信息（标题 / 明细 / 严重度 / 期限），不动状态。 */
    void update(ExceptionUpsertRequest request, String idempotencyKey);

    String assign(ExceptionActionRequest request, String idempotencyKey);

    String process(ExceptionActionRequest request, String idempotencyKey);

    /** 提交处理结论 → RESOLVED。 */
    String resolve(ExceptionActionRequest request, String idempotencyKey);

    /** 提交复核 → PENDING_REVIEW。 */
    String submitReview(ExceptionActionRequest request, String idempotencyKey);

    /** 复核通过 → CLOSED（自审禁止：处理人不能复核自己的单）。 */
    String review(ExceptionActionRequest request, String idempotencyKey);

    /** 复核驳回 → RETURNED，说明必填。 */
    String rejectReview(ExceptionActionRequest request, String idempotencyKey);

    /** 人工直接关闭（OPEN 不允许跳关闭，见状态矩阵 X1）。 */
    String close(ExceptionActionRequest request, String idempotencyKey);

    /** 重开：CLOSED / RESOLVED 之后返工，reopen_count + 1。 */
    String reopen(ExceptionActionRequest request, String idempotencyKey);

    /** 取消（误报）。 */
    String cancel(ExceptionActionRequest request, String idempotencyKey);

    /** 手动升级：提高 escalation_level，说明必填。 */
    String escalate(ExceptionActionRequest request, String idempotencyKey);

    List<String> availableActions(Long companyId, Long id);
}
