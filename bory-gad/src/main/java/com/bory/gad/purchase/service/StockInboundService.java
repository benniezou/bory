package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockInboundQuery;
import com.bory.gad.purchase.dto.StockInboundUpsertRequest;
import com.bory.gad.purchase.vo.StockInboundVO;

import java.util.List;

/**
 * 行政入库服务（GAD-02.1.7，状态矩阵 02.5.3.2.5）。
 *
 * <p>读写合并在一个服务接口（本切片无独立查询服务交付项），但写侧方法自带事务边界：
 * {@link #confirm} 在同一事务里完成主表 CAS → 明细 → 余额增量 → 流水 → 留痕 → 幂等，
 * 库存流水与余额不允许跨事务分离（矩阵 D09 / IN-X07）。
 */
public interface StockInboundService {

    IPage<StockInboundVO> page(StockInboundQuery query);

    StockInboundVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    /**
     * 由验收单生成入库草稿。
     *
     * <p>前置：{@code gad_receipt.status = ACCEPTED} 且未关闭且入库维度未完成；
     * 一张验收单只能生成一张入库单（uk(company_id, receipt_id)）。
     *
     * @return 入库单ID
     */
    String create(StockInboundUpsertRequest request, String idempotencyKey);

    /** 提交复核：review_status NOT_REQUIRED/REJECTED → PENDING。 */
    void submit(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 确认过账（= 库存生效）：PENDING → APPROVED + CONFIRMED，确认人不得是提交人。 */
    void confirm(Long companyId, Long id, Integer version, String remark, String idempotencyKey);

    /** 复核退回：审核维度 PENDING → REJECTED，业务态保持 DRAFT。 */
    void reject(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 取消：仅未过账单据可整单取消（已生效走冲销，不属本切片）。 */
    void cancel(Long companyId, Long id, Integer version, String reason, String idempotencyKey);
}
