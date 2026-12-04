package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.dto.OsIssueSaveDTO;
import com.bory.outsource.domain.vo.OsMaterialIssueDetailVO;

/**
 * 委外发料服务：草稿保存/删除与确认发料。
 * <p>发料单确认时一次完成：工厂仓出库过账 → 外协仓入仓台账 → 用料已发量与成本回填 → 订单执行状态刷新；
 * 取消/修改仅限草稿，确认后一律拒绝。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceIssueService
{
    /**
     * 分页查询：按订单/发料状态/发料日期范围（params.beginTime/endTime）/发料单号。
     */
    IPage<OsMaterialIssue> selectIssuePage(Page<OsMaterialIssue> page, OsMaterialIssue query);

    /**
     * 聚合详情：发料单主档 + 明细行。
     */
    OsMaterialIssueDetailVO selectIssueDetail(Long id);

    /**
     * 保存草稿：新建生成发料单号；修改仅限草稿，明细整单重建。
     * <p>草稿只落单不动库存；发料数量是否超需求余额、库存是否充足留到确认时校验。</p>
     *
     * @return 发料单 ID
     * @throws com.bory.common.exception.ServiceException 订单状态不允许发料 / 用料非本厂供料 / 数量或库位不合法
     */
    Long saveIssue(OsIssueSaveDTO dto, String operator);

    /**
     * 删除草稿：物理删明细、逻辑删主档；确认后的发料单一律拒绝。
     */
    void removeIssue(Long id, String operator);

    /**
     * 确认发料：校验需求余额与可用库存，一次出库过账并按行写外协仓台账。
     *
     * @throws com.bory.common.exception.ServiceException 余额不足（OS_ISSUE_QTY_EXCEED）/
     *         库存行不存在（OS_ISSUE_STOCK_NOT_FOUND）/ 单据已确认（OS_ISSUE_CONFIRMED_LOCK）
     */
    void confirmIssue(Long id, String operator);
}
