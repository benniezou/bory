package com.bory.mes.production.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.MrpPurchaseSuggestion;
import com.bory.mes.production.domain.dto.MrpConvertRequest;
import com.bory.mes.production.domain.vo.MrpConvertResultVO;
import com.bory.mes.production.domain.vo.MrpRunResultVO;

/**
 * MRP 净需求运算服务
 * <p>
 * 口径：毛需求 = 未结案工单用料行的 Σ(需求 − 已领 + 已退) 按物料汇总；
 * 净缺口 = 毛需求 − 库存可用量 − 工单有效预占量 − 同物料已占用建议量（OPEN 或已转未删申请），> 0 才新增建议（一物料一条）。
 * 运算只读工单与库存，不依赖销售模块；转采购只到「生成草稿申请」，审批与转单归采购侧。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public interface IMrpService
{
    /**
     * 全量净需求运算，新建议回填来源批次ID；planRunId 为空时等同旧口径
     */
    MrpRunResultVO runGlobalMrp(String operator, Long planRunId);

    /**
     * 建议分页查询（状态精确，物料编码/名称模糊，按需求日期升序；可选按来源批次过滤）
     */
    IPage<MrpPurchaseSuggestion> selectSuggestionPage(Page<MrpPurchaseSuggestion> page, MrpPurchaseSuggestion query);

    /**
     * 忽略建议：仅 OPEN 可忽略，置为 IGNORED 后不再参与净需求扣减
     */
    void ignoreSuggestion(Long id, String operator);

    /**
     * 勾选的 OPEN 建议合并转成一张草稿采购申请，回写 status=CONVERTED 与申请单号。
     * 逐行锁建议后校验状态，任一行不符即整单回滚（不存在部分成功）。
     *
     * @param request  转单入参（建议ID + 可选的数量/建议供应商/预计单价）
     * @param operator 操作人
     * @return 新申请的ID/单号/行数
     */
    MrpConvertResultVO convertToRequisition(MrpConvertRequest request, String operator);
}
