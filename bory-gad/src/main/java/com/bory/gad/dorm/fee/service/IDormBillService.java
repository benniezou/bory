package com.bory.gad.dorm.fee.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.fee.dto.DormBillActionRequest;
import com.bory.gad.dorm.fee.dto.DormBillPaymentRequest;
import com.bory.gad.dorm.fee.dto.DormBillQuery;
import com.bory.gad.dorm.fee.dto.DormBillUpsertRequest;
import com.bory.gad.dorm.fee.vo.DormBillVO;

/** GAD-06 批次6D 宿舍费用账单服务（gad_dormitory_bill）。 */
public interface IDormBillService {

    IPage<DormBillVO> page(DormBillQuery query);

    DormBillVO detail(Long companyId, Long id);

    String create(DormBillUpsertRequest request, String rawKey);

    void update(Long id, DormBillUpsertRequest request, String rawKey);

    /** DRAFT→CONFIRMED：确认人不得为创建人，至少一条明细且 total_amount == Σ 明细金额。 */
    void confirm(Long companyId, Long id, DormBillActionRequest request, String rawKey);

    /** CONFIRMED→ISSUED：写入 issued_at。 */
    void issue(Long companyId, Long id, DormBillActionRequest request, String rawKey);

    /** ISSUED/PARTIAL_PAID→PARTIAL_PAID/PAID：累加已支付金额并重算未结金额。 */
    void recordPayment(Long companyId, Long id, DormBillPaymentRequest request, String rawKey);

    /** DRAFT/CONFIRMED/ISSUED/PARTIAL_PAID→VOID：PAID 与已归集 SYNCED 禁止作废。 */
    void voidBill(Long companyId, Long id, DormBillActionRequest request, String rawKey);
}
