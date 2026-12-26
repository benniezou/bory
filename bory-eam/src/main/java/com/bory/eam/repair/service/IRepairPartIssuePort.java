package com.bory.eam.repair.service;

import java.util.List;

import com.bory.eam.repair.domain.dto.RepairPartIssueCommand;
import com.bory.eam.repair.domain.vo.RepairPartIssueDraftView;

/**
 * 维修备件领料端口
 * <p>
 * 库存并入 bory-erp 后资产模块不能直接依赖 bory-erp（否则与 purchase → asset
 * 构成模块环），备件登记需要的领料草稿由库存模块实现本端口提供。
 * 运行期由 Spring 注入唯一实现，资产模块单独测试时使用替身。
 * </p>
 *
 * @author bory
 * @date 2026-12-11
 */
public interface IRepairPartIssuePort
{
    /**
     * 按来源单据查最新一张草稿出库单，没有返回 null。
     */
    RepairPartIssueDraftView selectDraft(String issueType, String sourceDocType, Long sourceDocId);

    /**
     * 新建草稿出库单，返回单据ID。
     */
    Long createIssue(RepairPartIssueCommand command, String operator);

    /**
     * 向草稿追加明细行（追加式，不动既有行）。
     */
    void appendItems(Long issueId, List<RepairPartIssueCommand.Item> items, String operator);
}
