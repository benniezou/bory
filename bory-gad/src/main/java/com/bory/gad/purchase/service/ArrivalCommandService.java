package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.ArrivalUpsertRequest;

/**
 * 到货登记写侧（GAD-02.1.6 §4/§5）。
 *
 * <p>到货与验收是两条独立事实链：到货只登记实到量与凭证，<b>不产生任何库存动作</b>
 * （02.5.3.2.4 C-16）。验收进度由验收侧回写，到货侧不提供改状态接口。
 */
public interface ArrivalCommandService {

    /** @return 到货登记ID（字符串，防精度丢失） */
    String create(ArrivalUpsertRequest request, String idempotencyKey);

    /** 修改：仅 REGISTERED 且未被验收引用时允许整组重建明细。 */
    void update(ArrivalUpsertRequest request, String idempotencyKey);

    /** 作废：仅未进入验收的登记可作废，原因必填。 */
    void cancel(Long companyId, Long id, Integer version, String reason, String idempotencyKey);
}
