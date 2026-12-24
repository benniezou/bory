package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsOrderChange;
import com.bory.outsource.domain.dto.OsOrderChangeSaveDTO;

/**
 * 委外订单变更服务：发起冻结变更快照，审批通过才回写订单。
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceOrderChangeService
{
    /**
     * 分页查询变更单：订单/类型/状态/变更单号。
     */
    IPage<OsOrderChange> selectChangePage(Page<OsOrderChange> page, OsOrderChange query);

    /**
     * 发起变更：仅 APPROVED/IN_PROGRESS 订单；before 快照为订单头+明细+用料，after 快照为提交行。
     *
     * @return 变更单 ID
     */
    Long createChange(OsOrderChangeSaveDTO dto, String operator);

    /**
     * 审批通过：按快照回写明细/用料并重算金额，变更单置 APPROVED。
     */
    void approveChange(Long id, String operator);

    /**
     * 驳回：只记录 REJECTED，不改订单。
     */
    void rejectChange(Long id, String operator);
}
