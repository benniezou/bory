package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockReturnQuery;
import com.bory.gad.purchase.dto.StockReturnUpsertRequest;
import com.bory.gad.purchase.vo.StockReturnVO;

import java.util.List;

/**
 * 库存退库写读编排（GAD-02.2.3，本线只做 STOCK_RETURN）。
 *
 * <p>双状态：review_result（检查结论 ACCEPTED/REJECTED/PARTIAL）× status（业务态）。
 * ACCEPTANCE_RETURN 属到货验收线，本服务创建的单据一律 STOCK_RETURN。
 */
public interface StockReturnService {

    IPage<StockReturnVO> page(StockReturnQuery query);

    StockReturnVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    String create(StockReturnUpsertRequest request, String idempotencyKey);

    void update(StockReturnUpsertRequest request, String idempotencyKey);

    void submit(Long companyId, Long id, String idempotencyKey);

    /** 入库检查：写检查三段数量与质量状况；检查人 ≠ 制单人/退用人（服务端校验）。 */
    void review(Long companyId, Long id, List<com.bory.gad.purchase.dto.StockReturnLineInput> lines,
                String comment, String idempotencyKey);

    /** 库存确认过账（确认人 ≠ 制单人/退用人/检查人）：三分类回补 + 流水 + 原单行回写，单事务。 */
    void confirm(Long companyId, Long id, String idempotencyKey);

    void cancel(Long companyId, Long id, String reason, String idempotencyKey);

    /** 仅草稿可删（del_flag 逻辑删除）。 */
    void remove(Long companyId, Long id, String idempotencyKey);
}
