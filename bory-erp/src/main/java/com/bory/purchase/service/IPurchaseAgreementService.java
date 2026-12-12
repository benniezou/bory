package com.bory.purchase.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.AgreementChange;

/**
 * 厂商合约 Service 接口
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IPurchaseAgreementService
{
    /**
     * 分页查询合约（按编号/名称/供应商/类型/状态/有效期筛选）
     */
    IPage<Agreement> selectAgreementPage(Page<Agreement> page, Agreement query);

    /**
     * 合约详情（含物料范围与变更记录）
     */
    Agreement selectAgreementById(Long id);

    /**
     * 新增合约（草稿态，编码中心发号）
     */
    Long createAgreement(Agreement agreement);

    /**
     * 修改合约（仅草稿/待审核可改；实质条款变更写版本留痕）
     */
    void updateAgreement(Agreement agreement);

    /**
     * 修改合约并附变更原因（仅草稿/待审核可改；实质条款变更行内 version_no+1，
     * 并向 agreement_change 写条款级前后值留痕，原因超长按列宽截断）
     */
    void updateAgreement(Agreement agreement, String reason);

    /**
     * 删除合约（仅草稿可删，级联逻辑删物料范围）
     */
    void deleteAgreements(Long[] ids);

    /**
     * 状态流转：submit/approve/reject/activate/pause/resume/terminate
     */
    void changeAgreementStatus(Long id, String action, String reason);

    /**
     * 过期自动处理：生效中/已暂停且有效期已过的合约置为 EXPIRED（定时任务调用）
     *
     * @return 本次过期的合约数量
     */
    int expireOverdueAgreements();

    /**
     * 查询某合约的变更记录
     */
    List<AgreementChange> selectChanges(Long agreementId);
}
