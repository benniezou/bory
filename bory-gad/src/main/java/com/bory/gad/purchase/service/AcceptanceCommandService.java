package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.AcceptanceUpsertRequest;

/**
 * 验收写侧（GAD-02.1.6 §6，状态矩阵 02.5.3.2.4）。
 *
 * <p>动作端点各自独立：{@code submit / review(通过) / reject / cancel}，
 * 不提供通用改状态接口。数量等式 {@code 实收 = 合格 + 不合格} 在服务端强校验。
 */
public interface AcceptanceCommandService {

    /** @return 验收单ID */
    String create(AcceptanceUpsertRequest request, String idempotencyKey);

    /** 草稿修改：整组重建明细，等式与未验量上限一并重校验。 */
    void update(AcceptanceUpsertRequest request, String idempotencyKey);

    /** 提交复核：DRAFT → SUBMITTED，验收人即提交人时记录 inspector。 */
    void submit(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 复核通过：SUBMITTED → ACCEPTED，回写到货明细累计量、到货状态与请购已验收量。 */
    void approve(Long companyId, Long id, Integer version, String comment, String reviewResult,
                 String idempotencyKey);

    /** 复核驳回：SUBMITTED → REJECTED（终态），到货标记 REJECTED。 */
    void reject(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 取消草稿：DRAFT → CANCELLED，已提交的验收单不可取消。 */
    void cancel(Long companyId, Long id, Integer version, String reason, String idempotencyKey);
}
