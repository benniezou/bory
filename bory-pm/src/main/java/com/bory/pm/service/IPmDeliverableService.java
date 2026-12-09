package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectDeliverable;
import com.bory.pm.domain.dto.PmDeliverableDeliverDTO;
import com.bory.pm.domain.dto.PmDeliverableReviewDTO;
import com.bory.pm.domain.dto.PmDeliverableSaveDTO;

/**
 * 项目交付物服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmDeliverableService
{
    /** 分页查询交付物（项目 + 类型/审核状态/交付状态/阶段/关键字） */
    IPage<PmProjectDeliverable> pageDeliverables(Page<PmProjectDeliverable> page, PmProjectDeliverable query);

    PmProjectDeliverable getDeliverable(Long id);

    /** 新增交付物：PM_DELIVERABLE 取号，审核 PENDING / 交付 PLANNED 默认 */
    Long createDeliverable(PmDeliverableSaveDTO dto);

    boolean updateDeliverable(PmDeliverableSaveDTO dto);

    /** 删除：交付状态为 DELIVERED/ACCEPTED 时禁止 */
    boolean deleteDeliverables(Long[] ids);

    /** 审核：写审核状态与审核意见 */
    boolean review(Long id, PmDeliverableReviewDTO dto);

    /** 交付：要求审核已通过，写 DELIVERED + 交付时间 */
    boolean deliver(Long id, PmDeliverableDeliverDTO dto);
}
