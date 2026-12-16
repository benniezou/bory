package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockIssueQuery;
import com.bory.gad.purchase.dto.StockIssueUpsertRequest;
import com.bory.gad.purchase.vo.StockIssueVO;

import java.util.List;

/**
 * 库存领用出库写读编排（GAD-02.2.2）。
 *
 * <p>状态动作各走各的端点：草稿 → 提交 → 审批 → 发放过账，另有驳回/取消/删除；
 * 不提供通用改状态入口，每次流转同事务写状态日志与审核留痕。
 */
public interface StockIssueService {

    IPage<StockIssueVO> page(StockIssueQuery query);

    StockIssueVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    /** @return 新建领用单主键（字符串，防精度丢失） */
    String create(StockIssueUpsertRequest request, String idempotencyKey);

    /** 仅草稿/已驳回可改；已驳回修改后回到草稿（编辑即重走审核）。 */
    void update(StockIssueUpsertRequest request, String idempotencyKey);

    void submit(Long companyId, Long id, String idempotencyKey);

    /** 审批通过（审核人 ≠ 提交人，服务端校验）。 */
    void approve(Long companyId, Long id, String comment, String idempotencyKey);

    void reject(Long companyId, Long id, String reason, String idempotencyKey);

    /** 发放过账（确认人 ≠ 提交人）：单事务完成余额扣减、每行流水、行状态与单据状态。 */
    void issue(Long companyId, Long id, String idempotencyKey);

    /** ISSUED 后不可取消（ISSUE-X07），只能走退库。 */
    void cancel(Long companyId, Long id, String reason, String idempotencyKey);

    /** 仅草稿可删除（表无 del_flag，物理删除主子表）。 */
    void remove(Long companyId, Long id, String idempotencyKey);
}
