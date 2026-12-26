package com.bory.inventory.integration;

import java.util.ArrayList;
import java.util.List;

import com.bory.eam.repair.domain.dto.RepairPartIssueCommand;
import com.bory.eam.repair.domain.vo.RepairPartIssueDraftView;
import com.bory.eam.repair.service.IRepairPartIssuePort;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.inventory.service.IInventoryIssueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 维修备件领料端口的库存侧实现（资产模块备件登记的跨模块出口）。
 * <p>
 * 只做入参映射与委托，不承载业务规则；草稿锁与追加口径由
 * {@link IInventoryIssueService} 保证，事务传播沿用调用方。
 * </p>
 *
 * @author bory
 * @date 2026-12-11
 */
@Service
public class RepairPartIssueAdapter implements IRepairPartIssuePort
{
    @Autowired
    private IInventoryIssueService inventoryIssueService;

    @Override
    public RepairPartIssueDraftView selectDraft(String issueType, String sourceDocType, Long sourceDocId)
    {
        InventoryIssue draft = inventoryIssueService.selectDraftBySourceDoc(issueType, sourceDocType, sourceDocId);
        if (draft == null)
        {
            return null;
        }
        RepairPartIssueDraftView view = new RepairPartIssueDraftView();
        view.setId(draft.getId());
        view.setIssueNo(draft.getIssueNo());
        view.setWarehouseSiteId(draft.getWarehouseSiteId());
        return view;
    }

    @Override
    public Long createIssue(RepairPartIssueCommand command, String operator)
    {
        InventoryIssue issue = new InventoryIssue();
        issue.setIssueType(command.getIssueType());
        issue.setSourceDocType(command.getSourceDocType());
        issue.setSourceDocId(command.getSourceDocId());
        issue.setSourceDocNo(command.getSourceDocNo());
        issue.setWarehouseSiteId(command.getWarehouseSiteId());
        issue.setHandlerName(command.getHandlerName());
        issue.setReceivingDept(command.getReceivingDept());
        issue.setItems(toIssueItems(command.getItems()));
        return inventoryIssueService.createIssue(issue, operator);
    }

    @Override
    public void appendItems(Long issueId, List<RepairPartIssueCommand.Item> items, String operator)
    {
        inventoryIssueService.appendIssueItems(issueId, toIssueItems(items), operator);
    }

    private List<InventoryIssueItem> toIssueItems(List<RepairPartIssueCommand.Item> items)
    {
        List<InventoryIssueItem> list = new ArrayList<>();
        if (items == null)
        {
            return list;
        }
        for (RepairPartIssueCommand.Item item : items)
        {
            InventoryIssueItem issueItem = new InventoryIssueItem();
            issueItem.setSourceLineId(item.getSourceLineId());
            issueItem.setMaterialId(item.getMaterialId());
            issueItem.setIssueQty(item.getIssueQty());
            issueItem.setLotNo(item.getLotNo());
            issueItem.setZoneSiteId(item.getZoneSiteId());
            issueItem.setLocationSiteId(item.getLocationSiteId());
            list.add(issueItem);
        }
        return list;
    }
}
