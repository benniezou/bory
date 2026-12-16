package com.bory.gad.eam.service.impl;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.service.impl.AssetAuditSupport;
import com.bory.gad.asset.service.impl.AssetSiteSupport;
import com.bory.gad.eam.domain.AssetRepairPart;
import com.bory.gad.eam.domain.AssetRepairRecord;
import com.bory.gad.eam.domain.dto.AssetRepairPartSaveDTO;
import com.bory.gad.eam.domain.vo.AssetRepairPartVO;
import com.bory.gad.eam.mapper.AssetRepairPartMapper;
import com.bory.gad.eam.mapper.AssetRepairRecordMapper;
import com.bory.gad.eam.service.IAssetRepairPartService;
import com.bory.common.exception.ServiceException;
import com.bory.gad.eam.domain.dto.RepairPartIssueCommand;
import com.bory.gad.eam.domain.vo.RepairPartIssueDraftView;
import com.bory.gad.eam.service.IRepairPartIssuePort;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.gad.site.domain.Site;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 维修备件服务实现
 * <p>
 * 口径（design §4.9）：备件行只记录计划领用；实际数量与成本落在出库单明细，
 * 两者用 {@code inv_issue_item.source_line_id = md_equipment_repair_part.id} 关联。
 * 登记只做追加：已过账的备件行一旦被删改，出库单与领用记录就脱钩。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Service
public class AssetRepairPartServiceImpl implements IAssetRepairPartService
{
    private static final String REPAIR_PENDING = "PENDING";
    private static final String REPAIR_IN_PROGRESS = "REPAIRING";
    private static final String MATERIAL_NORMAL = "0";
    private static final String ISSUE_TYPE = "REPAIR_PART";
    private static final String SOURCE_DOC_TYPE = "ASSET_REPAIR";
    /** 工单内备件行号步长：留空位给后续插行，不与出库明细行号对齐 */
    private static final int LINE_STEP = 10;

    @Autowired
    private AssetRepairPartMapper partMapper;

    @Autowired
    private AssetRepairRecordMapper repairMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private AssetSiteSupport siteSupport;

    @Autowired
    private IRepairPartIssuePort repairPartIssuePort;

    @Override
    public List<AssetRepairPartVO> selectByRepair(Long repairId)
    {
        return partMapper.selectPartVOs(repairId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveParts(Long repairId, AssetRepairPartSaveDTO dto)
    {
        if (dto == null || dto.getItems() == null || dto.getItems().isEmpty())
        {
            throw new ServiceException("备件明细不能为空");
        }
        if (dto.getItems().stream().anyMatch(Objects::isNull))
        {
            throw new ServiceException("备件明细存在空行");
        }
        // 1) 锁工单：完结/无法修复后不再接受登记
        AssetRepairRecord repair = repairId == null ? null : repairMapper.selectByIdForUpdate(repairId);
        if (repair == null)
        {
            throw new ServiceException("维修工单不存在：" + repairId);
        }
        if (!REPAIR_PENDING.equals(repair.getRepairStatus()) && !REPAIR_IN_PROGRESS.equals(repair.getRepairStatus()))
        {
            throw new ServiceException("工单状态【" + repair.getRepairStatus() + "】不允许登记备件：" + repair.getRepairNo());
        }

        // 2) 一次登记只能落一个仓库：草稿主档只有一个 warehouseSiteId
        Long warehouseSiteId = dto.getItems().get(0).getWarehouseSiteId();
        if (warehouseSiteId == null)
        {
            throw new ServiceException("出库仓库不能为空");
        }
        for (AssetRepairPartSaveDTO.Item item : dto.getItems())
        {
            if (!warehouseSiteId.equals(item.getWarehouseSiteId()))
            {
                throw new ServiceException("一次登记只能选择同一个出库仓库，请分批提交");
            }
        }
        Site warehouse = siteSupport.requireUsage(warehouseSiteId, AssetSiteSupport.USAGE_WAREHOUSE);

        // 3) 既有草稿必须同仓：跨仓追加会在库存 updateIssue 阶段整单回滚，提前给明确提示
        RepairPartIssueDraftView draft = repairPartIssuePort.selectDraft(ISSUE_TYPE, SOURCE_DOC_TYPE, repairId);
        if (draft != null && !warehouseSiteId.equals(draft.getWarehouseSiteId()))
        {
            throw new ServiceException("该工单已有其它仓库的领料草稿：" + draft.getIssueNo()
                    + "，请先处理或按同一仓库登记");
        }

        // 4) 物料批量校验 + 服务端回填快照
        List<Long> materialIds = dto.getItems().stream()
                .map(AssetRepairPartSaveDTO.Item::getMaterialId)
                .filter(Objects::nonNull).toList();
        if (materialIds.size() != dto.getItems().size())
        {
            throw new ServiceException("备件物料不能为空");
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(materialIds);
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(materials.values().stream()
                .map(Material::getBaseUnitId).filter(Objects::nonNull).distinct().toList());

        // 5) 先落备件行拿到雪花 ID，再把 ID 写进出库明细的 sourceLineId
        int lineNo = partMapper.maxLineNo(repairId);
        List<AssetRepairPart> newParts = new ArrayList<>();
        List<RepairPartIssueCommand.Item> issueItems = new ArrayList<>();
        for (AssetRepairPartSaveDTO.Item item : dto.getItems())
        {
            Material material = materials.get(item.getMaterialId());
            if (material == null)
            {
                throw new ServiceException("备件物料不存在或已删除：" + item.getMaterialId());
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                throw new ServiceException("备件物料已停用或淘汰：" + material.getMaterialCode());
            }
            if (item.getPlanQty() == null || item.getPlanQty().signum() <= 0)
            {
                throw new ServiceException("备件计划领用量必须大于 0：" + material.getMaterialCode());
            }
            Site zone = requireSubSite(item.getZoneSiteId(), warehouse, "库区");
            requireSubSite(item.getLocationSiteId(), zone, "库位");

            lineNo += LINE_STEP;
            AssetRepairPart part = new AssetRepairPart();
            part.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
            part.setRepairId(repairId);
            part.setAssetId(repair.getAssetId());
            part.setLineNo(lineNo);
            part.setMaterialId(material.getId());
            part.setMaterialCode(material.getMaterialCode());
            part.setMaterialName(material.getMaterialName());
            part.setSpecModel(material.getSpecModel());
            part.setUnitId(material.getBaseUnitId());
            part.setUnitName(material.getBaseUnitId() == null ? null : unitNames.get(material.getBaseUnitId()));
            part.setPlanQty(item.getPlanQty().setScale(4, RoundingMode.HALF_UP));
            partMapper.insert(part);
            newParts.add(part);

            RepairPartIssueCommand.Item issueItem = new RepairPartIssueCommand.Item();
            issueItem.setSourceLineId(part.getId());
            issueItem.setMaterialId(material.getId());
            issueItem.setIssueQty(part.getPlanQty());
            issueItem.setLotNo(item.getLotNo());
            issueItem.setZoneSiteId(item.getZoneSiteId());
            issueItem.setLocationSiteId(item.getLocationSiteId());
            issueItems.add(issueItem);
        }

        // 6) 生成/取用领料草稿
        Long issueId;
        if (draft == null)
        {
            RepairPartIssueCommand command = new RepairPartIssueCommand();
            command.setIssueType(ISSUE_TYPE);
            command.setSourceDocType(SOURCE_DOC_TYPE);
            command.setSourceDocId(repairId);
            command.setSourceDocNo(repair.getRepairNo());
            command.setWarehouseSiteId(warehouseSiteId);
            command.setHandlerName(repair.getRepairPersonName());
            command.setReceivingDept(repair.getRepairPersonName());
            command.setItems(issueItems);
            issueId = repairPartIssuePort.createIssue(command, AssetAuditSupport.currentOperator());
        }
        else
        {
            // 草稿追加：库存服务锁内读最新明细再追加，不整单替换，不覆盖仓管的并发修改
            repairPartIssuePort.appendItems(draft.getId(), issueItems, AssetAuditSupport.currentOperator());
            issueId = draft.getId();
        }

        // 7) 批量回填备件行的 issue_id（同时刷新审计列）
        List<Long> partIds = newParts.stream().map(AssetRepairPart::getId).toList();
        AssetRepairPart patch = new AssetRepairPart();
        patch.setIssueId(issueId);
        patch.setUpdateBy(AssetAuditSupport.currentOperator());
        patch.setGmtModified(new Date());
        partMapper.update(patch, new LambdaUpdateWrapper<AssetRepairPart>()
                .in(AssetRepairPart::getId, partIds));
        for (AssetRepairPart part : newParts)
        {
            part.setIssueId(issueId);
        }
        return issueId;
    }

    /** 库区/库位必填，且必须落在父节点子树内（库存出库明细锁定到库位，无法留空后补） */
    private Site requireSubSite(Long siteId, Site parent, String label)
    {
        if (siteId == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        Site node = siteSupport.requireEnabledSite(siteId);
        if (!AssetSiteSupport.isWithin(node, parent))
        {
            throw new ServiceException(String.format("%s【%s】不属于【%s】", label,
                    siteSupport.buildFullPathName(node), siteSupport.buildFullPathName(parent)));
        }
        return node;
    }
}
