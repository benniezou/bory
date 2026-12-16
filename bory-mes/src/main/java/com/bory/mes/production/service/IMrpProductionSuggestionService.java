package com.bory.mes.production.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.MrpProductionSuggestion;
import com.bory.mes.production.domain.dto.MrpPushRequest;
import com.bory.mes.production.domain.vo.MrpPushResultVO;

/**
 * MRP 生产建议服务
 * <p>
 * 建议来源是全量运算中制造件的逐行净需求（OPEN）；下推时按
 * 「物料 + BOM 层级 + 需求周桶 + 父工单」合单建草稿工单，一个建议只允许下推一次。
 * 已下推的建议不再作为供应参与运算，改由 MRP 工单的剩余产出接管。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
public interface IMrpProductionSuggestionService
{
    /**
     * 生产建议分页查询（单号/物料/状态/批次/根工单）
     */
    IPage<MrpProductionSuggestion> selectSuggestionPage(Page<MrpProductionSuggestion> page,
            MrpProductionSuggestion query);

    /**
     * 忽略建议：仅 OPEN 可忽略，忽略后退出供应扣减
     */
    void ignoreSuggestion(Long id, String operator);

    /**
     * 勾选的 OPEN 建议合单下推建工单（BOM 层级升序，父子关系落 rel 表）
     */
    MrpPushResultVO pushToWorkOrders(MrpPushRequest request, String operator);
}
