package com.bory.qc.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.domain.dto.QcTransitionLine;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.domain.QcInspLot;
import com.bory.qc.domain.QcInspResult;
import com.bory.qc.domain.QcInspStockLink;
import com.bory.qc.domain.QcItem;
import com.bory.qc.domain.QcNcr;
import com.bory.qc.domain.dto.QcJudgeDecision;
import com.bory.qc.domain.dto.QcJudgeSubmitDTO;
import com.bory.qc.domain.dto.QcReceiptLotCommand;
import com.bory.qc.domain.dto.QcReceiptLotLine;
import com.bory.qc.domain.dto.QcResultItem;
import com.bory.qc.domain.vo.QcLotDetailVO;
import com.bory.qc.mapper.QcBaselineMapper;
import com.bory.qc.mapper.QcInspLotMapper;
import com.bory.qc.mapper.QcInspResultMapper;
import com.bory.qc.mapper.QcInspStockLinkMapper;
import com.bory.qc.mapper.QcItemMapper;
import com.bory.qc.mapper.QcNcrMapper;
import com.bory.qc.service.IQcInspectionService;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 检验批服务实现
 * <p>
 * 建批：按收货明细幂等建批（唯一键兜底并发重复触发），只建命中基线的行；
 * 判定：锁批后逐行校验数量守恒，一次调用完成「库存状态转换 + 实测结果 + NCR + 结单」，
 * 全部在同事务内，任一步失败整体回滚（design 2.1）。
 * 取消：单批取消与收货作废前批量取消；已完成批次存在时拒绝作废。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Service
public class QcInspectionServiceImpl implements IQcInspectionService
{
    /** 检验类型：来料检验 */
    private static final String INSP_TYPE_IQC = "IQC";

    /** 检验批状态 */
    private static final String INSP_STATUS_PENDING = "PENDING";
    private static final String INSP_STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String INSP_STATUS_COMPLETED = "COMPLETED";
    private static final String INSP_STATUS_CANCELLED = "CANCELLED";

    /** 判定结论：未判定 */
    private static final String INSP_RESULT_NONE = "NONE";

    /** 库存放行状态 */
    private static final String RELEASE_NOT_RELEASED = "NOT_RELEASED";
    private static final String RELEASE_PARTIAL_RELEASED = "PARTIAL_RELEASED";
    private static final String RELEASE_RELEASED = "RELEASED";
    private static final String RELEASE_FAILED = "FAILED";

    /** 库存状态 */
    private static final String STOCK_IQC_PENDING = "IQC_PENDING";
    private static final String STOCK_AVAILABLE = "AVAILABLE";
    private static final String STOCK_HOLD = "HOLD";

    /** 桥接行状态 */
    private static final String LINK_STATUS_PENDING = "PENDING";
    private static final String LINK_STATUS_COMPLETED = "COMPLETED";

    /** 编码规则与库存动作标识 */
    private static final String RULE_IQC = "QC_IQC";
    private static final String RULE_NCR = "QC_NCR";
    private static final String EVENT_RELEASE = "RELEASE";

    /** 抽样方案：全检 */
    private static final String SAMPLING_FULL = "FULL";

    /** NCR 缺省值 */
    private static final String NCR_DISPOSITION_PENDING = "PENDING";
    private static final String NCR_STATUS_OPEN = "OPEN";
    private static final String DEFAULT_DEFECT_LEVEL = "MAJOR";
    private static final String DEFAULT_DEFECT_SUMMARY = "IQC检验判定不合格隔离";

    @Autowired
    private QcInspLotMapper lotMapper;

    @Autowired
    private QcInspStockLinkMapper linkMapper;

    @Autowired
    private QcInspResultMapper resultMapper;

    @Autowired
    private QcNcrMapper ncrMapper;

    @Autowired
    private QcItemMapper itemMapper;

    @Autowired
    private QcBaselineMapper baselineMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IInventoryPostingService inventoryPostingService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QcInspLot> selectLotPage(Page<QcInspLot> page, QcInspLot query)
    {
        QcInspLot q = query == null ? new QcInspLot() : query;
        LambdaQueryWrapper<QcInspLot> wrapper = new LambdaQueryWrapper<QcInspLot>()
                .like(StringUtils.hasText(q.getInspNo()), QcInspLot::getInspNo, q.getInspNo())
                .like(StringUtils.hasText(q.getSourceNo()), QcInspLot::getSourceNo, q.getSourceNo())
                .like(StringUtils.hasText(q.getMaterialCode()), QcInspLot::getMaterialCode, q.getMaterialCode())
                .eq(q.getMaterialId() != null, QcInspLot::getMaterialId, q.getMaterialId())
                .eq(q.getSupplierId() != null, QcInspLot::getSupplierId, q.getSupplierId())
                .eq(StringUtils.hasText(q.getInspStatus()), QcInspLot::getInspStatus, q.getInspStatus())
                .eq(StringUtils.hasText(q.getReleaseStatus()), QcInspLot::getReleaseStatus, q.getReleaseStatus())
                .orderByDesc(QcInspLot::getGmtCreate)
                .orderByDesc(QcInspLot::getId);
        return lotMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int createLotsFromReceipt(QcReceiptLotCommand command)
    {
        if (command == null || command.getReceiptId() == null)
        {
            throw new ServiceException("收货单ID不能为空");
        }
        if (command.getLines() == null || command.getLines().isEmpty())
        {
            return 0;
        }
        String operator = StringUtils.hasText(command.getOperator()) ? command.getOperator() : "system";
        Map<Long, String> whCodeCache = new HashMap<>();
        int created = 0;
        for (QcReceiptLotLine line : command.getLines())
        {
            if (line == null || line.getBaselineId() == null
                    || line.getQty() == null || line.getQty().signum() <= 0)
            {
                // 免检行不建批；数量为 0 的行没有待检库存
                continue;
            }
            if (line.getReceiptItemId() == null)
            {
                throw new ServiceException("收货明细ID不能为空");
            }
            if (line.getMaterialId() == null || line.getWarehouseId() == null || line.getLocationId() == null)
            {
                throw new ServiceException(String.format("收货行（行号 %s）物料或仓储信息不完整，无法建立检验批",
                        line.getLineNo()));
            }
            String idempotencyKey = buildLotIdempotencyKey(command.getReceiptId(), line.getReceiptItemId());
            if (countLotByIdempotencyKey(idempotencyKey) > 0)
            {
                continue;
            }
            InventoryBalance balance = findPendingBalance(line);
            if (balance == null)
            {
                throw new ServiceException(String.format("收货行（行号 %s）未找到待检库存，请确认库存过账结果",
                        line.getLineNo()));
            }
            QcInspLot lot = buildLot(command, line, balance, idempotencyKey, operator, whCodeCache);
            try
            {
                lotMapper.insert(lot);
            }
            catch (DuplicateKeyException e)
            {
                // 并发重复触发：另一个事务已建出同幂等键的批
                continue;
            }
            linkMapper.insert(buildLink(lot.getId(), balance, line.getQty(), operator));
            created++;
        }
        return created;
    }

    @Override
    public QcLotDetailVO selectLotDetail(Long id)
    {
        QcInspLot lot = id == null ? null : lotMapper.selectById(id);
        if (lot == null)
        {
            throw new ServiceException("检验批不存在或已删除");
        }
        QcLotDetailVO vo = new QcLotDetailVO();
        vo.setLot(lot);

        List<QcInspStockLink> links = linkMapper.selectList(new LambdaQueryWrapper<QcInspStockLink>()
                .eq(QcInspStockLink::getInspId, id)
                .orderByAsc(QcInspStockLink::getId));
        vo.setStockLinks(buildStockLinkViews(links));

        List<QcInspResult> results = resultMapper.selectList(new LambdaQueryWrapper<QcInspResult>()
                .eq(QcInspResult::getInspId, id)
                .orderByAsc(QcInspResult::getItemId)
                .orderByAsc(QcInspResult::getSampleSeq));
        vo.setResults(results);

        List<QcItem> items = lot.getBaselineId() == null ? new ArrayList<>()
                : itemMapper.selectList(new LambdaQueryWrapper<QcItem>()
                        .eq(QcItem::getBaselineId, lot.getBaselineId())
                        .orderByAsc(QcItem::getSortOrder)
                        .orderByAsc(QcItem::getId));
        vo.setItems(buildItemViews(items, results));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeJudge(QcJudgeSubmitDTO dto, String operator)
    {
        validateJudgeSubmit(dto);
        QcInspLot lot = lotMapper.selectByIdForUpdate(dto.getInspId());
        if (lot == null)
        {
            throw new ServiceException("检验批不存在或已删除");
        }
        if (INSP_STATUS_COMPLETED.equals(lot.getInspStatus()) || INSP_STATUS_CANCELLED.equals(lot.getInspStatus()))
        {
            throw new ServiceException("该检验批已完成判定或已取消，请勿重复提交");
        }

        List<QcInspStockLink> links = linkMapper.selectList(new LambdaQueryWrapper<QcInspStockLink>()
                .eq(QcInspStockLink::getInspId, lot.getId()));
        if (links == null || links.isEmpty())
        {
            throw new ServiceException("检验批没有待检库存关联，无法判定");
        }
        Map<Long, QcInspStockLink> linkById = new HashMap<>();
        BigDecimal totalSource = BigDecimal.ZERO;
        for (QcInspStockLink link : links)
        {
            linkById.put(link.getId(), link);
            totalSource = totalSource.add(nvl(link.getQtySource()));
        }

        // 第一步：逐行校验数量守恒并组装库存转换指令
        Set<Long> decidedLinkIds = new HashSet<>();
        Map<Long, QcJudgeDecision> decisionsByLink = new LinkedHashMap<>();
        List<QcTransitionLine> transitions = new ArrayList<>();
        BigDecimal totalPass = BigDecimal.ZERO;
        BigDecimal totalHold = BigDecimal.ZERO;
        int lineNo = 0;
        for (QcJudgeDecision decision : dto.getDecisions())
        {
            if (decision == null || decision.getLinkId() == null)
            {
                throw new ServiceException("库存处置明细缺少关联行ID");
            }
            QcInspStockLink link = linkById.get(decision.getLinkId());
            if (link == null)
            {
                throw new ServiceException("非法的库存关联明细ID: " + decision.getLinkId());
            }
            if (!decidedLinkIds.add(link.getId()))
            {
                throw new ServiceException("库存关联行[" + link.getId() + "]被重复判定");
            }
            BigDecimal passQty = nvl(decision.getPassQty());
            BigDecimal holdQty = nvl(decision.getHoldQty());
            if (passQty.signum() < 0 || holdQty.signum() < 0)
            {
                throw new ServiceException("放行数量与冻结数量不能为负");
            }
            if (passQty.add(holdQty).compareTo(nvl(link.getQtySource())) != 0)
            {
                throw new ServiceException("库存行[" + link.getStockId() + "]放行与冻结数量之和必须等于待检数量");
            }
            if (passQty.signum() > 0)
            {
                lineNo++;
                transitions.add(buildTransitionLine(lineNo, link, STOCK_AVAILABLE, passQty, decision.getRemark()));
            }
            if (holdQty.signum() > 0)
            {
                lineNo++;
                transitions.add(buildTransitionLine(lineNo, link, STOCK_HOLD, holdQty, decision.getRemark()));
            }
            totalPass = totalPass.add(passQty);
            totalHold = totalHold.add(holdQty);
            decisionsByLink.put(link.getId(), decision);
        }
        if (decidedLinkIds.size() != links.size())
        {
            throw new ServiceException("判定必须覆盖该检验批的全部待检库存行");
        }

        // 第二步：库存状态转换（同事务，成对流水，幂等键含检验单号与行号）
        QcTransitionCommand command = new QcTransitionCommand();
        command.setInspId(lot.getId());
        command.setInspNo(lot.getInspNo());
        command.setEventKey(EVENT_RELEASE);
        command.setOperator(operator);
        command.setLines(transitions);
        inventoryPostingService.postQcStatusTransition(command);

        // 第三步：实测结果（可空）
        saveResults(lot.getId(), dto.getItems(), operator);

        // 第四步：有冻结数量则生成 NCR
        if (totalHold.signum() > 0)
        {
            createNcr(lot, links, dto, totalHold, operator);
        }

        // 第五步：回写桥接行
        for (QcInspStockLink link : links)
        {
            QcJudgeDecision decision = decisionsByLink.get(link.getId());
            BigDecimal passQty = nvl(decision.getPassQty());
            BigDecimal holdQty = nvl(decision.getHoldQty());
            link.setQtyReleased(passQty);
            link.setQtyRejected(holdQty);
            link.setQtyHold(holdQty);
            link.setStatus(LINK_STATUS_COMPLETED);
            link.setUpdateBy(operator);
            linkMapper.updateById(link);
        }

        // 第六步：结单
        Date now = new Date();
        lot.setQtyPass(totalPass);
        lot.setQtyRej(totalHold);
        lot.setReleaseQty(totalPass);
        lot.setInspStatus(INSP_STATUS_COMPLETED);
        lot.setInspResult(dto.getInspResult());
        lot.setInspectorName(operator);
        lot.setInspectedAt(now);
        lot.setLastReleaseAt(now);
        lot.setReleaseStatus(resolveReleaseStatus(totalPass, totalSource));
        lot.setUpdateBy(operator);
        lotMapper.updateById(lot);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelLot(Long id, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("检验批ID不能为空");
        }
        QcInspLot lot = lotMapper.selectByIdForUpdate(id);
        if (lot == null)
        {
            throw new ServiceException("检验批不存在或已删除");
        }
        if (!INSP_STATUS_PENDING.equals(lot.getInspStatus()) && !INSP_STATUS_IN_PROGRESS.equals(lot.getInspStatus()))
        {
            throw new ServiceException("只有待检或检验中的检验批可以取消");
        }
        lot.setInspStatus(INSP_STATUS_CANCELLED);
        lot.setUpdateBy(operator);
        lotMapper.updateById(lot);
        closeLinks(List.of(id), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelLotsForReceipt(Long receiptId, String operator)
    {
        if (receiptId == null)
        {
            return;
        }
        List<QcInspLot> lots = lotMapper.selectList(new LambdaQueryWrapper<QcInspLot>()
                .eq(QcInspLot::getSourceType, QcReceiptLotCommand.SOURCE_TYPE_PURCHASE_RECEIPT)
                .eq(QcInspLot::getSourceId, receiptId));
        if (lots == null || lots.isEmpty())
        {
            return;
        }
        for (QcInspLot lot : lots)
        {
            if (INSP_STATUS_COMPLETED.equals(lot.getInspStatus()))
            {
                throw new ServiceException("收货单[" + lot.getSourceNo()
                        + "]存在已完成的检验批，请先处理检验/退货，不允许作废");
            }
        }
        List<Long> cancelledLotIds = new ArrayList<>();
        for (QcInspLot lot : lots)
        {
            if (INSP_STATUS_CANCELLED.equals(lot.getInspStatus()))
            {
                continue;
            }
            QcInspLot update = new QcInspLot();
            update.setId(lot.getId());
            update.setInspStatus(INSP_STATUS_CANCELLED);
            update.setUpdateBy(operator);
            lotMapper.updateById(update);
            cancelledLotIds.add(lot.getId());
        }
        closeLinks(cancelledLotIds, operator);
    }

    @Override
    public Map<String, Object> selectStats()
    {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("pendingCount", lotMapper.selectCount(new LambdaQueryWrapper<QcInspLot>()
                .eq(QcInspLot::getInspStatus, INSP_STATUS_PENDING)));
        stats.put("inProgressCount", lotMapper.selectCount(new LambdaQueryWrapper<QcInspLot>()
                .eq(QcInspLot::getInspStatus, INSP_STATUS_IN_PROGRESS)));
        stats.put("releasedTodayCount", lotMapper.selectCount(new LambdaQueryWrapper<QcInspLot>()
                .eq(QcInspLot::getReleaseStatus, RELEASE_RELEASED)
                .ge(QcInspLot::getLastReleaseAt, startOfToday())));
        stats.put("failedCount", lotMapper.selectCount(new LambdaQueryWrapper<QcInspLot>()
                .eq(QcInspLot::getReleaseStatus, RELEASE_FAILED)));
        return stats;
    }

    private void validateJudgeSubmit(QcJudgeSubmitDTO dto)
    {
        if (dto == null || dto.getInspId() == null)
        {
            throw new ServiceException("检验批ID不能为空");
        }
        if (!StringUtils.hasText(dto.getInspResult()))
        {
            throw new ServiceException("质量判定结论不能为空");
        }
        if (dto.getDecisions() == null || dto.getDecisions().isEmpty())
        {
            throw new ServiceException("库存处置拆分明细不能为空");
        }
    }

    /**
     * 待检库存余额按「物料 + 仓库 + 库区 + 库位 + 批次 + IQC_PENDING」定位；
     * 收货行未带库区时不加该条件（库位已能唯一确定库区）。
     */
    private InventoryBalance findPendingBalance(QcReceiptLotLine line)
    {
        List<InventoryBalance> rows = balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getMaterialId, line.getMaterialId())
                .eq(InventoryBalance::getWarehouseSiteId, line.getWarehouseId())
                .eq(line.getZoneSiteId() != null, InventoryBalance::getZoneSiteId, line.getZoneSiteId())
                .eq(InventoryBalance::getLocationSiteId, line.getLocationId())
                .eq(InventoryBalance::getLotNo, normalizeLotNo(line.getLotNo()))
                .eq(InventoryBalance::getStockStatus, STOCK_IQC_PENDING)
                .orderByDesc(InventoryBalance::getId));
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }

    private QcInspLot buildLot(QcReceiptLotCommand command, QcReceiptLotLine line, InventoryBalance balance,
            String idempotencyKey, String operator, Map<Long, String> whCodeCache)
    {
        BigDecimal qty = scale6(line.getQty());
        QcInspLot lot = new QcInspLot();
        lot.setInspNo(businessCodeService.generate(RULE_IQC));
        lot.setInspType(INSP_TYPE_IQC);
        lot.setInspectionRound(1);
        lot.setBaselineId(line.getBaselineId());
        lot.setSourceType(QcReceiptLotCommand.SOURCE_TYPE_PURCHASE_RECEIPT);
        lot.setSourceId(command.getReceiptId());
        lot.setSourceNo(command.getReceiptNo());
        lot.setSourceLineId(line.getReceiptItemId());
        lot.setSourceLineNo(line.getLineNo() == null ? null : String.valueOf(line.getLineNo()));
        lot.setSupplierId(command.getSupplierId());
        lot.setSupplierName(command.getSupplierName());
        lot.setMaterialId(line.getMaterialId());
        lot.setMaterialCode(firstText(line.getMaterialCode(), balance.getMaterialCode()));
        lot.setMaterialName(firstText(line.getMaterialName(), balance.getMaterialName()));
        lot.setUnit(firstText(line.getUnit(), balance.getBaseUom()));
        lot.setWarehouseId(line.getWarehouseId());
        lot.setWhCode(resolveWhCode(line, whCodeCache));
        lot.setLocationId(line.getLocationId());
        lot.setInventoryLotId(balance.getLotId());
        lot.setBatchNo(balance.getLotNo());
        lot.setTotalQty(qty);
        lot.setSampleQty(SAMPLING_FULL.equals(resolveSamplingPlan(line.getBaselineId())) ? qty : BigDecimal.ZERO);
        lot.setQtyPass(BigDecimal.ZERO);
        lot.setQtyRej(BigDecimal.ZERO);
        lot.setReleaseQty(BigDecimal.ZERO);
        lot.setInspStatus(INSP_STATUS_PENDING);
        lot.setInspResult(INSP_RESULT_NONE);
        lot.setReleaseStatus(RELEASE_NOT_RELEASED);
        lot.setIdempotencyKey(idempotencyKey);
        lot.setCreateBy(operator);
        lot.setUpdateBy(operator);
        return lot;
    }

    private QcInspStockLink buildLink(Long inspId, InventoryBalance balance, BigDecimal qty, String operator)
    {
        QcInspStockLink link = new QcInspStockLink();
        link.setInspId(inspId);
        link.setStockId(balance.getId());
        link.setWarehouseId(balance.getWarehouseSiteId());
        link.setLocationId(balance.getLocationSiteId());
        link.setInventoryLotId(balance.getLotId());
        link.setQtySource(scale6(qty));
        link.setQtyReleased(BigDecimal.ZERO);
        link.setQtyRejected(BigDecimal.ZERO);
        link.setQtyHold(BigDecimal.ZERO);
        link.setStatus(LINK_STATUS_PENDING);
        link.setCreateBy(operator);
        link.setUpdateBy(operator);
        return link;
    }

    private QcTransitionLine buildTransitionLine(int lineNo, QcInspStockLink link, String toStatus,
            BigDecimal qty, String remark)
    {
        QcTransitionLine transitionLine = new QcTransitionLine();
        transitionLine.setLineNo(lineNo);
        transitionLine.setSourceBalanceId(link.getStockId());
        transitionLine.setFromStatus(STOCK_IQC_PENDING);
        transitionLine.setToStatus(toStatus);
        transitionLine.setQty(qty);
        transitionLine.setRemark(remark);
        return transitionLine;
    }

    /**
     * 实测结果整批写入；标准值与上下限以基线项目为准，回传值只做缺省补充。
     */
    private void saveResults(Long inspId, List<QcResultItem> items, String operator)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        Set<Long> itemIds = new HashSet<>();
        for (QcResultItem item : items)
        {
            if (item != null && item.getItemId() != null)
            {
                itemIds.add(item.getItemId());
            }
        }
        Map<Long, QcItem> standardById = new HashMap<>();
        if (!itemIds.isEmpty())
        {
            List<QcItem> standards = itemMapper.selectBatchIds(itemIds);
            if (standards != null)
            {
                for (QcItem standard : standards)
                {
                    standardById.put(standard.getId(), standard);
                }
            }
        }
        for (QcResultItem item : items)
        {
            if (item == null)
            {
                continue;
            }
            QcItem standard = item.getItemId() == null ? null : standardById.get(item.getItemId());
            QcInspResult result = new QcInspResult();
            result.setInspId(inspId);
            result.setItemId(item.getItemId());
            result.setItemCode(firstText(item.getItemCode(), standard == null ? null : standard.getItemCode()));
            result.setItemName(firstText(item.getItemName(), standard == null ? null : standard.getItemName()));
            result.setSampleSeq(item.getSampleSeq() == null ? 0 : item.getSampleSeq());
            result.setValueType(firstText(item.getValueType(), standard == null ? null : standard.getValueType()));
            result.setMeasuredVal(item.getMeasuredVal());
            result.setMeasuredText(item.getMeasuredText());
            if (standard != null)
            {
                result.setStandardVal(standard.getStandardVal());
                result.setUpperLimit(standard.getUpperLimit());
                result.setLowerLimit(standard.getLowerLimit());
            }
            result.setItemResult(item.getItemResult());
            result.setDefectQty(item.getDefectQty());
            result.setDefectCode(item.getDefectCode());
            result.setDefectDesc(item.getDefectDesc());
            result.setAttachmentUrls(item.getAttachmentUrls());
            result.setCreateBy(operator);
            result.setUpdateBy(operator);
            resultMapper.insert(result);
        }
    }

    /**
     * NCR 快照以检验批主档为准；单库位批次回填来源余额行与库位，多库位场景留空。
     */
    private void createNcr(QcInspLot lot, List<QcInspStockLink> links, QcJudgeSubmitDTO dto,
            BigDecimal qtyNg, String operator)
    {
        QcNcr ncr = new QcNcr();
        ncr.setNcrNo(businessCodeService.generate(RULE_NCR));
        ncr.setInspId(lot.getId());
        if (links.size() == 1)
        {
            QcInspStockLink link = links.get(0);
            ncr.setSourceStockId(link.getStockId());
            ncr.setLocationId(link.getLocationId());
            ncr.setInventoryLotId(link.getInventoryLotId());
        }
        ncr.setSourceType(INSP_TYPE_IQC);
        ncr.setMaterialId(lot.getMaterialId());
        ncr.setMaterialCode(lot.getMaterialCode());
        ncr.setMaterialName(lot.getMaterialName());
        ncr.setBatchNo(lot.getBatchNo());
        ncr.setWarehouseId(lot.getWarehouseId());
        ncr.setSupplierId(lot.getSupplierId());
        ncr.setQtyNg(qtyNg);
        ncr.setQtyHold(qtyNg);
        ncr.setQtyDisposed(BigDecimal.ZERO);
        ncr.setDefectLevel(StringUtils.hasText(dto.getDefectLevel()) ? dto.getDefectLevel() : DEFAULT_DEFECT_LEVEL);
        ncr.setDefectSummary(StringUtils.hasText(dto.getDefectSummary()) ? dto.getDefectSummary() : DEFAULT_DEFECT_SUMMARY);
        ncr.setDispositionType(NCR_DISPOSITION_PENDING);
        ncr.setNcrStatus(NCR_STATUS_OPEN);
        ncr.setHandlerName(operator);
        ncr.setCreateBy(operator);
        ncr.setUpdateBy(operator);
        ncrMapper.insert(ncr);
    }

    /**
     * 取消/关闭检验批时同步关闭桥接行：库存仍保持待检，由收货冲销或后续流程处理。
     */
    private void closeLinks(List<Long> inspIds, String operator)
    {
        if (inspIds == null || inspIds.isEmpty())
        {
            return;
        }
        linkMapper.update(null, new LambdaUpdateWrapper<QcInspStockLink>()
                .in(QcInspStockLink::getInspId, inspIds)
                .ne(QcInspStockLink::getStatus, LINK_STATUS_COMPLETED)
                .set(QcInspStockLink::getStatus, LINK_STATUS_COMPLETED)
                .set(QcInspStockLink::getUpdateBy, operator)
                .set(QcInspStockLink::getGmtModified, new Date()));
    }

    private List<QcLotDetailVO.StockLinkVO> buildStockLinkViews(List<QcInspStockLink> links)
    {
        List<QcLotDetailVO.StockLinkVO> views = new ArrayList<>();
        if (links == null || links.isEmpty())
        {
            return views;
        }
        Set<Long> stockIds = new HashSet<>();
        for (QcInspStockLink link : links)
        {
            if (link.getStockId() != null)
            {
                stockIds.add(link.getStockId());
            }
        }
        Map<Long, String> locationCodes = new HashMap<>();
        if (!stockIds.isEmpty())
        {
            List<InventoryBalance> balances = balanceMapper.selectBatchIds(stockIds);
            if (balances != null)
            {
                for (InventoryBalance balance : balances)
                {
                    locationCodes.put(balance.getId(), balance.getLocationCode());
                }
            }
        }
        for (QcInspStockLink link : links)
        {
            QcLotDetailVO.StockLinkVO view = new QcLotDetailVO.StockLinkVO();
            view.setLink(link);
            view.setLocationCode(locationCodes.get(link.getStockId()));
            views.add(view);
        }
        return views;
    }

    private List<QcLotDetailVO.ItemResultVO> buildItemViews(List<QcItem> items, List<QcInspResult> results)
    {
        List<QcLotDetailVO.ItemResultVO> views = new ArrayList<>();
        Map<Long, List<QcInspResult>> resultsByItem = new HashMap<>();
        if (results != null)
        {
            for (QcInspResult result : results)
            {
                if (result.getItemId() != null)
                {
                    resultsByItem.computeIfAbsent(result.getItemId(), key -> new ArrayList<>()).add(result);
                }
            }
        }
        if (items != null)
        {
            for (QcItem item : items)
            {
                QcLotDetailVO.ItemResultVO view = new QcLotDetailVO.ItemResultVO();
                view.setItem(item);
                List<QcInspResult> itemResults = resultsByItem.get(item.getId());
                if (itemResults != null)
                {
                    view.setResults(itemResults);
                }
                views.add(view);
            }
        }
        // 基线被删除后历史批仍应可追溯：按实测结果快照回构检验项目
        if (views.isEmpty() && !resultsByItem.isEmpty())
        {
            for (Map.Entry<Long, List<QcInspResult>> entry : resultsByItem.entrySet())
            {
                QcInspResult first = entry.getValue().get(0);
                QcItem snapshot = new QcItem();
                snapshot.setId(entry.getKey());
                snapshot.setItemCode(first.getItemCode());
                snapshot.setItemName(first.getItemName());
                snapshot.setValueType(first.getValueType());
                snapshot.setStandardVal(first.getStandardVal());
                snapshot.setUpperLimit(first.getUpperLimit());
                snapshot.setLowerLimit(first.getLowerLimit());
                QcLotDetailVO.ItemResultVO view = new QcLotDetailVO.ItemResultVO();
                view.setItem(snapshot);
                view.setResults(entry.getValue());
                views.add(view);
            }
        }
        return views;
    }

    private String resolveWhCode(QcReceiptLotLine line, Map<Long, String> cache)
    {
        if (StringUtils.hasText(line.getWhCode()))
        {
            return line.getWhCode();
        }
        return cache.computeIfAbsent(line.getWarehouseId(), warehouseId -> {
            Site site = siteMapper.selectById(warehouseId);
            return site == null ? null : site.getSiteCode();
        });
    }

    private String resolveSamplingPlan(Long baselineId)
    {
        if (baselineId == null)
        {
            return null;
        }
        QcBaseline baseline = baselineMapper.selectById(baselineId);
        return baseline == null ? null : baseline.getSamplingPlan();
    }

    private String resolveReleaseStatus(BigDecimal totalPass, BigDecimal totalSource)
    {
        if (totalPass.signum() == 0)
        {
            return RELEASE_NOT_RELEASED;
        }
        return totalPass.compareTo(totalSource) == 0 ? RELEASE_RELEASED : RELEASE_PARTIAL_RELEASED;
    }

    private Long countLotByIdempotencyKey(String idempotencyKey)
    {
        return lotMapper.selectCount(new LambdaQueryWrapper<QcInspLot>()
                .eq(QcInspLot::getIdempotencyKey, idempotencyKey));
    }

    private String buildLotIdempotencyKey(Long receiptId, Long receiptItemId)
    {
        return "QC:LOT:" + receiptId + ":" + receiptItemId;
    }

    private String normalizeLotNo(String lotNo)
    {
        return StringUtils.hasText(lotNo) ? lotNo.trim() : "";
    }

    private String firstText(String preferred, String fallback)
    {
        return StringUtils.hasText(preferred) ? preferred : fallback;
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal scale6(BigDecimal value)
    {
        return nvl(value).setScale(6, RoundingMode.HALF_UP);
    }

    private Date startOfToday()
    {
        return Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
