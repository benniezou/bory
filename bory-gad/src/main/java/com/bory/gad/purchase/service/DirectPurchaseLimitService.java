package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.DirectPurchaseLimitQuery;
import com.bory.gad.purchase.dto.DirectPurchaseLimitUpsertRequest;
import com.bory.gad.purchase.vo.DirectPurchaseLimitVO;

import java.math.BigDecimal;

/**
 * 零星采购限额配置 + 执行时授权校验（GAD-02.1.5 §4）。
 *
 * <p>三重校验：经办人角色命中 role_key + 物品分类命中（NULL=全部分类）+ 单笔金额 ≤ 上限，
 * 任一不满足即拒绝，错误信息必须指明触发的是哪条规则。
 */
public interface DirectPurchaseLimitService {

    IPage<DirectPurchaseLimitVO> page(DirectPurchaseLimitQuery query);

    DirectPurchaseLimitVO detail(Long companyId, Long id);

    /** 新建限额（ACTIVE 起始；同角色+分类重复拒绝）。 */
    String create(DirectPurchaseLimitUpsertRequest request, String idempotencyKey);

    /** 调整限额金额/生效区间（CAS）。 */
    void update(DirectPurchaseLimitUpsertRequest request, String idempotencyKey);

    /** 启用（重新生效需通过重复配置检测）。 */
    void enable(Long companyId, Long id, Integer version, String idempotencyKey);

    /** 停用（立即对执行校验失效）。 */
    void disable(Long companyId, Long id, Integer version, String reason, String idempotencyKey);

    /** 删除（仅停用过的记录允许；ACTIVE 请走停用）。 */
    void remove(Long companyId, Long id, Integer version, String idempotencyKey);

    /**
     * 直接采购授权三重校验（执行单创建/提交时调用）：
     * 通过则返回命中的授权依据（ROLE_LIMIT/CATEGORY_LIMIT/AMOUNT_LIMIT），
     * 不通过抛 ServiceException 且信息指明触发的是哪条规则。
     */
    String assertDirectPurchaseAllowed(Long companyId, Long executorUserId, Long categoryId,
                                       java.time.LocalDate purchaseDate, BigDecimal singleAmount);

    /**
     * 拆单规避三式检测（同任务同日 / 同供应商+分类 30 日 / 同经办人月度），
     * 命中即拒绝并说明触发的算式；通过则返回核查结论文本（写 split_check_note）。
     */
    String assertNoSplitAvoidance(Long companyId, Long taskId, Long supplierId, Long categoryId,
                                  java.time.LocalDate purchaseDate, Long executorUserId,
                                  BigDecimal singleAmount, Long excludeExecutionId);
}
