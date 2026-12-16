package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.RequisitionUpsertRequest;

/**
 * 请购单写侧（GAD-02.1.3）：动作各走各的端点，无通用改状态入口。
 *
 * <p>每次状态流转同事务写 gad_status_log（业务/审核两维分列）+ gad_review_record 留痕；
 * 写操作要求幂等键。
 */
public interface RequisitionCommandService {

    /** 草稿新建：编码引擎发号，申请人与部门取登录上下文（RQ-E12）。 */
    String create(RequisitionUpsertRequest request, String idempotencyKey);

    /** 草稿保存：仅 DRAFT/REJECTED 业务态可整单改明细。 */
    void update(RequisitionUpsertRequest request, String idempotencyKey);

    /** 提交（02.1.1 §7 / IT-E06 闸门）：明细物品必须全部 ACTIVE，待确认物品整单拒绝并列名。 */
    void submit(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 撤回：仅提交人可撤回；业务态回 DRAFT，审核态记 WITHDRAWN。 */
    void withdraw(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 审核通过：审核人不得是提交人；批准量落定（默认=请购量，C-189 未定砍量）。 */
    void approve(Long companyId, Long id, Integer version, String comment, String idempotencyKey);

    /** 审核驳回：意见必填；两维同步 REJECTED。 */
    void reject(Long companyId, Long id, Integer version, String comment, String idempotencyKey);

    /** 变更：changeType BASIC 不返审、DEMAND/COST 返审（02.1.3 §6），change_count 累加。 */
    void change(RequisitionUpsertRequest request, String idempotencyKey);

    /** 整单取消：仅 APPROVED 且无任何下游数量（D03 / RQ-E05）。 */
    void cancel(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 关闭：仅 COMPLETED，且无未分派行、无未完结采购任务（D06 / REQ-X08）。 */
    void close(Long companyId, Long id, Integer version, String reason, String idempotencyKey);
}
