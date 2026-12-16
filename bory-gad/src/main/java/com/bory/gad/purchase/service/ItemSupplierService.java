package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.ItemQuotationUpsertRequest;
import com.bory.gad.purchase.dto.ItemSupplierUpsertRequest;
import com.bory.gad.purchase.vo.ItemQuotationVO;
import com.bory.gad.purchase.vo.ItemSupplierVO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 物品供应商关联 + 报价历史（GAD-02.1.2）。
 *
 * <p>关联四态 PENDING/ACTIVE/SUSPENDED/TERMINATED；报价只追加不改，
 * 更正=新增记录并标记原记录，作废=is_void 状态位（记录保留历史，Q4/Q5/Q6）。
 */
public interface ItemSupplierService {

    IPage<ItemSupplierVO> pageLinkages(Long companyId, Long itemId, String status, String keyword,
                                        long pageNum, long pageSize);

    /** 请购/比价下拉：仅 ACTIVE（SV-E07），默认供应商与优选排前。 */
    List<ItemSupplierVO> options(Long companyId, Long itemId);

    ItemSupplierVO detail(Long companyId, Long id);

    /** 建档：物品须 ACTIVE、供应商经主数据校验有效、换算系数 > 0；落 PENDING。 */
    String create(ItemSupplierUpsertRequest request, String idempotencyKey);

    /** 修改：物品/供应商身份字段不可变更；TERMINATED 终态不可改。 */
    void update(ItemSupplierUpsertRequest request, String idempotencyKey);

    /** 确认 PENDING→ACTIVE：确认人不得是建档人（SV-E09）。 */
    void confirm(Long companyId, Long id, String idempotencyKey);

    /** 暂停 ACTIVE→SUSPENDED：原因必填写入流转日志。 */
    void suspend(Long companyId, Long id, String reason, String idempotencyKey);

    /** 恢复 SUSPENDED→ACTIVE：重校验物品 ACTIVE，并按标志位重排默认/优选。 */
    void resume(Long companyId, Long id, String idempotencyKey);

    /** 终止（终态）：原因必填，清默认/优选位。 */
    void terminate(Long companyId, Long id, String reason, String idempotencyKey);

    // ------------------------------------------------------------ 报价历史

    /** 报价列表（倒序）：过期保留展示但标记 expired，不参与比价（Q3）。 */
    List<ItemQuotationVO> listQuotations(Long companyId, Long itemId, Long supplierId, int limit);

    /** 当前有效报价（预估单价默认带出）：已确认且未作废未更正、有效期内最新一条（§5.3）。 */
    ItemQuotationVO currentQuotation(Long companyId, Long itemId, Long supplierId);

    /** 登记报价：只追加；编号优先服务端按 GAD_ITEM_QUOTATION 发号，手工编号兼容保留。 */
    String createQuotation(ItemQuotationUpsertRequest request, String idempotencyKey);

    /** 确认报价（Q4）：is_confirmed=1，审计写 gad_review_record（SUPPLY_QUOTATION）。 */
    void confirmQuotation(Long companyId, Long id, String comment, String idempotencyKey);

    /** 作废报价（Q5）：is_void=1 + 原因必填，记录保留历史；原因入流转日志。 */
    void voidQuotation(Long companyId, Long id, String reason, String idempotencyKey);

    /** 更正报价（Q6）：新增记录 corrected_from_id 指向原记录，原记录 is_corrected=1；更正链仅一层。 */
    String correctQuotation(Long companyId, Long id, ItemQuotationUpsertRequest request,
                            String correctReason, String idempotencyKey);

    /**
     * 报价转关联（02.1.2 §5）：同物品+供应商已有记录则更新并回填 source_quotation_id，
     * 否则新建 PENDING 关联；换算系数必须 > 0。
     */
    String convertQuotation(Long companyId, Long quotationId, BigDecimal itemQtyPerSupplierUnit,
                            String idempotencyKey);
}
