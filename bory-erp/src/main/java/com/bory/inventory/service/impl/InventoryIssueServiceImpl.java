package com.bory.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.domain.dto.OutboundLine;
import com.bory.inventory.mapper.InventoryIssueItemMapper;
import com.bory.inventory.mapper.InventoryIssueMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.inventory.service.IInventoryIssueService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 仓库出库单服务实现
 * <p>
 * 保存只落单据与明细，不动库存；过账把明细翻译成 OutboundCommand 交给
 * IInventoryPostingService，由台账服务统一完成余额行扣减与流水写入。
 * 物料编码/名称/规格/单位一律以物料主档为准；批次号按物料 is_batch 管控。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class InventoryIssueServiceImpl implements IInventoryIssueService
{
    /** 编码规则：出库单 */
    private static final String RULE_CODE = "STOCK_ISSUE";

    /** 单据类型（台账 doc_type） */
    private static final String DOC_TYPE = "STOCK_ISSUE";

    /** 出库类型：生产领料 / 销售出库 / 其他出库 / 维修备件 */
    private static final Set<String> ALLOWED_TYPES = Set.of("PRODUCTION_PICK", "SALES_OUT", "OTHER", "REPAIR_PART");

    private static final String ISSUE_TYPE_REPAIR_PART = "REPAIR_PART";

    private static final String DOC_DRAFT = "DRAFT";

    private static final String DOC_POSTED = "POSTED";

    private static final String DOC_CANCELLED = "CANCELLED";

    private static final String DOC_REVERSED = "REVERSED";

    private static final String SITE_ENABLED = "ENABLED";

    private static final String MATERIAL_NORMAL = "0";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    @Autowired
    private InventoryIssueMapper issueMapper;

    @Autowired
    private InventoryIssueItemMapper itemMapper;

    @Autowired
    private InventoryTransactionMapper transactionMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IInventoryPostingService postingService;

    @Override
    public IPage<InventoryIssue> selectIssuePage(Page<InventoryIssue> page, InventoryIssue query)
    {
        InventoryIssue q = query == null ? new InventoryIssue() : query;
        LambdaQueryWrapper<InventoryIssue> wrapper = new LambdaQueryWrapper<InventoryIssue>()
                .like(StringUtils.hasText(q.getIssueNo()), InventoryIssue::getIssueNo, q.getIssueNo())
                .eq(StringUtils.hasText(q.getIssueType()), InventoryIssue::getIssueType, q.getIssueType())
                .eq(StringUtils.hasText(q.getDocStatus()), InventoryIssue::getDocStatus, q.getDocStatus())
                .eq(q.getWarehouseSiteId() != null, InventoryIssue::getWarehouseSiteId, q.getWarehouseSiteId())
                .orderByDesc(InventoryIssue::getGmtCreate)
                .orderByDesc(InventoryIssue::getId);
        return issueMapper.selectPage(page, wrapper);
    }

    @Override
    public InventoryIssue selectIssueById(Long id)
    {
        InventoryIssue issue = issueMapper.selectById(id);
        if (issue == null)
        {
            throw new ServiceException("出库单不存在或已删除");
        }
        issue.setItems(selectItems(id));
        return issue;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createIssue(InventoryIssue issue, String operator)
    {
        // 客户端请求号作为创建幂等键：重复点击/超时重试返回首次生成的出库单
        String requestId = issue.getRequestId() == null ? null : issue.getRequestId().trim();
        if (StringUtils.hasText(requestId))
        {
            InventoryIssue existing = issueMapper.selectOne(new LambdaQueryWrapper<InventoryIssue>()
                    .eq(InventoryIssue::getRequestId, requestId)
                    .last("LIMIT 1"));
            if (existing != null)
            {
                return existing.getId();
            }
        }
        issue.setRequestId(requestId);
        validateAndFill(issue);

        issue.setId(null);
        issue.setIssueNo(businessCodeService.generate(RULE_CODE));
        if (issue.getIssueDate() == null)
        {
            issue.setIssueDate(LocalDate.now());
        }
        if (!StringUtils.hasText(issue.getHandlerName()))
        {
            issue.setHandlerName(operator);
        }
        issue.setDocStatus(DOC_DRAFT);
        issue.setTotalQty(sumQty(issue.getItems()));
        issue.setPostedBy(null);
        issue.setPostedTime(null);
        issue.setPostRequestId(null);
        issue.setCreateBy(operator);
        issue.setUpdateBy(operator);
        try
        {
            issueMapper.insert(issue);
        }
        catch (DataIntegrityViolationException e)
        {
            InventoryIssue existing = StringUtils.hasText(requestId)
                    ? issueMapper.selectOne(new LambdaQueryWrapper<InventoryIssue>()
                            .eq(InventoryIssue::getRequestId, requestId)
                            .last("LIMIT 1"))
                    : null;
            if (existing != null)
            {
                return existing.getId();
            }
            throw e;
        }
        saveItems(issue.getId(), issue.getItems(), operator);
        return issue.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateIssue(InventoryIssue issue, String operator)
    {
        if (issue == null || issue.getId() == null)
        {
            throw new ServiceException("出库单ID不能为空");
        }
        InventoryIssue existing = lockIssue(issue.getId());
        if (!DOC_DRAFT.equals(existing.getDocStatus()))
        {
            throw new ServiceException("仅草稿状态的出库单允许编辑");
        }
        validateAndFill(issue);
        inheritSourceLineIds(existing, issue);

        issue.setIssueNo(existing.getIssueNo());
        issue.setDocStatus(DOC_DRAFT);
        issue.setTotalQty(sumQty(issue.getItems()));
        issue.setCreateBy(null);
        issue.setUpdateBy(operator);
        issueMapper.updateById(issue);
        itemMapper.deleteByIssueId(issue.getId());
        saveItems(issue.getId(), issue.getItems(), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void appendIssueItems(Long issueId, List<InventoryIssueItem> items, String operator)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        InventoryIssue issue = lockIssue(issueId);
        if (!DOC_DRAFT.equals(issue.getDocStatus()))
        {
            throw new ServiceException("仅草稿状态的出库单允许编辑");
        }
        // 复用整单校验校验新增行；主档字段取锁内快照，不信任调用方传入
        InventoryIssue validation = new InventoryIssue();
        validation.setIssueType(issue.getIssueType());
        validation.setSourceDocType(issue.getSourceDocType());
        validation.setSourceDocId(issue.getSourceDocId());
        validation.setWarehouseSiteId(issue.getWarehouseSiteId());
        validation.setItems(items);
        validateAndFill(validation);

        // 锁内读最新明细（当前读，绕过 RR 快照），追加在末尾行号之后：不整单替换，仓管的并发修改不会被覆盖
        List<InventoryIssueItem> existing = itemMapper.selectByIssueIdForUpdate(issueId);
        int lineNo = existing.isEmpty() ? 0 : existing.get(existing.size() - 1).getLineNo();
        for (InventoryIssueItem item : items)
        {
            item.setId(null);
            item.setIssueId(issueId);
            item.setLineNo(++lineNo);
            item.setCreateBy(operator);
            item.setUpdateBy(operator);
            itemMapper.insert(item);
        }

        InventoryIssue update = new InventoryIssue();
        update.setId(issueId);
        update.setTotalQty((issue.getTotalQty() == null ? BigDecimal.ZERO : issue.getTotalQty()).add(sumQty(items)));
        update.setUpdateBy(operator);
        issueMapper.updateById(update);
    }

    /**
     * 维修备件草稿的明细来源行由资产侧写入，通用编辑入口不能把它弄丢：
     * 前端未回传 source_line_id 时按（物料+库区+库位）从库中既有行继承；
     * 回传了则必须指向本单既有行，防止一次保存把成本归集键清零（design §4.10）。
     */
    private void inheritSourceLineIds(InventoryIssue existing, InventoryIssue issue)
    {
        if (!ISSUE_TYPE_REPAIR_PART.equals(existing.getIssueType()))
        {
            return;
        }
        Map<String, Deque<Long>> pool = new HashMap<>();
        Set<Long> knownIds = new HashSet<>();
        for (InventoryIssueItem item : itemMapper.selectByIssueIdForUpdate(existing.getId()))
        {
            if (item.getSourceLineId() == null)
            {
                continue;
            }
            knownIds.add(item.getSourceLineId());
            // 显式回传的 ID 先从池中扣除，避免同一来源行既被显式使用又被继承分配到另一行
            if (!isExplicitSourceLine(item.getSourceLineId(), issue))
            {
                pool.computeIfAbsent(sourceLineKey(item), key -> new ArrayDeque<>()).add(item.getSourceLineId());
            }
        }
        Set<Long> assigned = new HashSet<>();
        for (InventoryIssueItem item : issue.getItems())
        {
            if (item.getSourceLineId() != null)
            {
                if (!knownIds.contains(item.getSourceLineId()))
                {
                    throw new ServiceException("维修备件明细来源行不存在：" + item.getSourceLineId());
                }
                // 同一来源行不能落到两行明细上，否则成本会被重复计入
                if (!assigned.add(item.getSourceLineId()))
                {
                    throw new ServiceException("维修备件明细来源行重复：" + item.getSourceLineId());
                }
                continue;
            }
            Deque<Long> candidates = pool.get(sourceLineKey(item));
            if (candidates != null && !candidates.isEmpty())
            {
                Long inherited = candidates.poll();
                item.setSourceLineId(inherited);
                assigned.add(inherited);
            }
        }
    }

    private static boolean isExplicitSourceLine(Long sourceLineId, InventoryIssue issue)
    {
        for (InventoryIssueItem item : issue.getItems())
        {
            if (sourceLineId.equals(item.getSourceLineId()))
            {
                return true;
            }
        }
        return false;
    }

    private static String sourceLineKey(InventoryIssueItem item)
    {
        return item.getMaterialId() + "|" + item.getZoneSiteId() + "|" + item.getLocationSiteId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postIssue(Long id, String operator)
    {
        InventoryIssue issue = lockIssue(id);
        if (DOC_POSTED.equals(issue.getDocStatus()))
        {
            // 幂等重试：已过账直接返回成功，不重复扣减
            return 0;
        }
        if (!DOC_DRAFT.equals(issue.getDocStatus()))
        {
            throw new ServiceException("仅草稿状态的出库单允许过账，当前状态：" + issue.getDocStatus());
        }
        List<InventoryIssueItem> items = selectItems(id);
        if (items.isEmpty())
        {
            throw new ServiceException("出库明细不能为空");
        }

        int written = postingService.postOutbound(buildCommand(issue, items, operator));
        backfillUnitCost(id, items);

        InventoryIssue update = new InventoryIssue();
        update.setId(id);
        update.setDocStatus(DOC_POSTED);
        update.setTotalQty(sumQty(items));
        update.setPostedBy(operator);
        update.setPostedTime(LocalDateTime.now());
        update.setPostRequestId("POST-" + id);
        update.setUpdateBy(operator);
        issueMapper.updateById(update);
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelIssue(Long id, String operator)
    {
        InventoryIssue issue = lockIssue(id);
        if (DOC_POSTED.equals(issue.getDocStatus()))
        {
            throw new ServiceException("已过账出库单不允许作废，请走冲销流程");
        }
        if (DOC_CANCELLED.equals(issue.getDocStatus()))
        {
            return 0;
        }
        InventoryIssue update = new InventoryIssue();
        update.setId(id);
        update.setDocStatus(DOC_CANCELLED);
        update.setUpdateBy(operator);
        issueMapper.updateById(update);
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reverseIssue(Long id, String operator)
    {
        InventoryIssue issue = lockIssue(id);
        if (DOC_REVERSED.equals(issue.getDocStatus()))
        {
            return 0;
        }
        if (!DOC_POSTED.equals(issue.getDocStatus()))
        {
            throw new ServiceException("仅已过账的出库单允许红冲，当前状态：" + issue.getDocStatus());
        }
        List<InventoryIssueItem> items = selectItems(id);
        int written = postingService.reverseOutbound(id, operator);
        // 预占随红字回补：退回本单已核销额度，订单可重新发货
        for (InventoryIssueItem item : items)
        {
            if (item.getReservationId() != null)
            {
                postingService.restoreReservation(item.getReservationId(), item.getIssueQty(), operator);
            }
        }

        InventoryIssue update = new InventoryIssue();
        update.setId(id);
        update.setDocStatus(DOC_REVERSED);
        update.setUpdateBy(operator);
        issueMapper.updateById(update);
        return written;
    }

    @Override
    public InventoryIssue selectDraftBySourceDoc(String issueType, String sourceDocType, Long sourceDocId)
    {
        if (sourceDocId == null || !StringUtils.hasText(issueType) || !StringUtils.hasText(sourceDocType))
        {
            throw new ServiceException("来源单据参数不完整");
        }
        // LIMIT 1 不能省：同一来源可能残留多张历史草稿，selectOne 不限行会抛 TooManyResultsException
        InventoryIssue draft = issueMapper.selectOne(new LambdaQueryWrapper<InventoryIssue>()
                .eq(InventoryIssue::getIssueType, issueType)
                .eq(InventoryIssue::getSourceDocType, sourceDocType)
                .eq(InventoryIssue::getSourceDocId, sourceDocId)
                .eq(InventoryIssue::getDocStatus, DOC_DRAFT)
                .orderByDesc(InventoryIssue::getId)
                .last("LIMIT 1"));
        if (draft != null)
        {
            draft.setItems(selectItems(draft.getId()));
        }
        return draft;
    }

    @Override
    public BigDecimal sumPostedMaterialCost(String issueType, String sourceDocType, Long sourceDocId)
    {
        if (sourceDocId == null || !StringUtils.hasText(issueType) || !StringUtils.hasText(sourceDocType))
        {
            return BigDecimal.ZERO;
        }
        List<InventoryIssue> issues = issueMapper.selectList(new LambdaQueryWrapper<InventoryIssue>()
                .eq(InventoryIssue::getIssueType, issueType)
                .eq(InventoryIssue::getSourceDocType, sourceDocType)
                .eq(InventoryIssue::getSourceDocId, sourceDocId)
                .eq(InventoryIssue::getDocStatus, DOC_POSTED));
        if (issues.isEmpty())
        {
            return BigDecimal.ZERO;
        }
        List<Long> issueIds = issues.stream().map(InventoryIssue::getId).toList();
        List<InventoryIssueItem> items = itemMapper.selectList(new LambdaQueryWrapper<InventoryIssueItem>()
                .in(InventoryIssueItem::getIssueId, issueIds));
        BigDecimal total = BigDecimal.ZERO;
        for (InventoryIssueItem item : items)
        {
            BigDecimal qty = item.getIssueQty() == null ? BigDecimal.ZERO : item.getIssueQty();
            BigDecimal cost = item.getUnitCost() == null ? BigDecimal.ZERO : item.getUnitCost();
            total = total.add(qty.multiply(cost));
        }
        return total;
    }

    /**
     * 主档 + 明细校验；同时把物料快照、批次规则、库存状态写回明细。
     */
    private void validateAndFill(InventoryIssue issue)
    {
        if (issue == null)
        {
            throw new ServiceException("出库单不能为空");
        }
        if (!ALLOWED_TYPES.contains(issue.getIssueType()))
        {
            throw new ServiceException("出库类型只支持生产领料/销售出库/其他出库/维修备件");
        }
        if (ISSUE_TYPE_REPAIR_PART.equals(issue.getIssueType())
                && (issue.getSourceDocId() == null || !StringUtils.hasText(issue.getSourceDocType())))
        {
            // 手工建单入口同一套校验：无来源的维修备件单不进成本口径（§4.10 按 source_line_id join），不允许落库
            throw new ServiceException("维修备件出库必须关联维修工单来源");
        }
        Site warehouse = requireSite(issue.getWarehouseSiteId(), "出库仓库");
        issue.setWarehouseName(warehouse.getSiteName());

        List<InventoryIssueItem> items = issue.getItems();
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("出库明细不能为空");
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(
                items.stream().map(InventoryIssueItem::getMaterialId).filter(Objects::nonNull).toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(
                materials.values().stream().map(Material::getBaseUnitId).filter(Objects::nonNull).distinct().toList());
        Map<Long, Site> siteCache = new HashMap<>();

        int index = 1;
        for (InventoryIssueItem item : items)
        {
            if (item == null)
            {
                throw new ServiceException(String.format("第 %d 行明细为空", index));
            }
            Material material = item.getMaterialId() == null ? null : materials.get(item.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除", index));
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】已停用或淘汰，不允许出库",
                        index, material.getMaterialCode()));
            }
            item.setMaterialCode(material.getMaterialCode());
            item.setMaterialName(material.getMaterialName());
            item.setSpecModel(material.getSpecModel());
            item.setBaseUnitId(material.getBaseUnitId());
            String baseUom = material.getBaseUnitId() == null ? null : unitNames.get(material.getBaseUnitId());
            if (!StringUtils.hasText(baseUom))
            {
                baseUom = item.getBaseUom();
            }
            if (!StringUtils.hasText(baseUom))
            {
                throw new ServiceException(String.format("第 %d 行基本单位缺失，请先维护物料的计量单位", index));
            }
            item.setBaseUom(baseUom);

            if (item.getIssueQty() == null || item.getIssueQty().signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行出库数量必须大于 0", index));
            }
            item.setIssueQty(item.getIssueQty().setScale(6, RoundingMode.HALF_UP));
            if ("1".equals(material.getIsBatch()))
            {
                if (!StringUtils.hasText(item.getLotNo()))
                {
                    throw new ServiceException(String.format("第 %d 行物料启用批次管理，必须填写批次号", index));
                }
                item.setLotNo(item.getLotNo().trim());
            }
            else
            {
                item.setLotNo("");
            }
            item.setStockStatus(StringUtils.hasText(item.getStockStatus())
                    ? item.getStockStatus().trim() : STOCK_AVAILABLE);
            if (!STOCK_AVAILABLE.equals(item.getStockStatus()))
            {
                throw new ServiceException(String.format("第 %d 行库存状态【%s】不允许出库，仅可用(AVAILABLE)状态可出库",
                        index, item.getStockStatus()));
            }

            if (item.getZoneSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行出库库区不能为空", index));
            }
            Site zone = requireSite(siteCache, item.getZoneSiteId(), "出库库区");
            if (!isUnder(zone, warehouse))
            {
                throw new ServiceException(String.format("第 %d 行库区【%s】不属于所选出库仓库",
                        index, zone.getSiteName()));
            }
            if (item.getLocationSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行出库库位不能为空", index));
            }
            Site location = requireSite(siteCache, item.getLocationSiteId(), "出库库位");
            if (!isUnder(location, zone))
            {
                throw new ServiceException(String.format("第 %d 行库位【%s】不属于所选库区",
                        index, location.getSiteName()));
            }

            item.setLineNo(index);
            item.setUnitCost(BigDecimal.ZERO.setScale(6));
            index++;
        }
    }

    private void saveItems(Long issueId, List<InventoryIssueItem> items, String operator)
    {
        int lineNo = 1;
        for (InventoryIssueItem item : items)
        {
            item.setId(null);
            item.setIssueId(issueId);
            item.setLineNo(lineNo++);
            item.setCreateBy(operator);
            item.setUpdateBy(operator);
            itemMapper.insert(item);
        }
    }

    private List<InventoryIssueItem> selectItems(Long issueId)
    {
        return itemMapper.selectList(new LambdaQueryWrapper<InventoryIssueItem>()
                .eq(InventoryIssueItem::getIssueId, issueId)
                .orderByAsc(InventoryIssueItem::getLineNo));
    }

    private OutboundCommand buildCommand(InventoryIssue issue, List<InventoryIssueItem> items, String operator)
    {
        OutboundCommand command = new OutboundCommand();
        command.setDocType(DOC_TYPE);
        command.setDocId(issue.getId());
        command.setDocNo(issue.getIssueNo());
        command.setBizType("ISSUE");
        command.setSourceDocNo(issue.getSourceDocNo());
        command.setWarehouseSiteId(issue.getWarehouseSiteId());
        command.setBizDate(issue.getIssueDate());
        command.setOperator(operator);
        for (InventoryIssueItem item : items)
        {
            OutboundLine line = new OutboundLine();
            line.setLineNo(item.getLineNo());
            line.setDocLineId(item.getId());
            line.setMaterialId(item.getMaterialId());
            line.setMaterialCode(item.getMaterialCode());
            line.setMaterialName(item.getMaterialName());
            line.setBaseUom(item.getBaseUom());
            line.setQty(item.getIssueQty());
            line.setZoneSiteId(item.getZoneSiteId());
            line.setLocationSiteId(item.getLocationSiteId());
            line.setLotNo(item.getLotNo());
            line.setStockStatus(item.getStockStatus());
            line.setReservationId(item.getReservationId());
            command.getLines().add(line);
        }
        return command;
    }

    /**
     * 过账后把流水记账单价回填到明细行，作为成本快照。
     */
    private void backfillUnitCost(Long issueId, List<InventoryIssueItem> items)
    {
        List<InventoryTransaction> txs = transactionMapper.selectList(
                new LambdaQueryWrapper<InventoryTransaction>()
                        .eq(InventoryTransaction::getDocType, DOC_TYPE)
                        .eq(InventoryTransaction::getDocId, issueId)
                        .eq(InventoryTransaction::getDirection, "OUT"));
        for (InventoryIssueItem item : items)
        {
            for (InventoryTransaction tx : txs)
            {
                if (tx.getDocLineId() != null && tx.getDocLineId().equals(item.getId()))
                {
                    InventoryIssueItem update = new InventoryIssueItem();
                    update.setId(item.getId());
                    update.setUnitCost(tx.getUnitCost());
                    itemMapper.updateById(update);
                    break;
                }
            }
        }
    }

    private BigDecimal sumQty(List<InventoryIssueItem> items)
    {
        BigDecimal total = BigDecimal.ZERO.setScale(6);
        for (InventoryIssueItem item : items)
        {
            if (item.getIssueQty() != null)
            {
                total = total.add(item.getIssueQty());
            }
        }
        return total;
    }

    private InventoryIssue lockIssue(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("出库单ID不能为空");
        }
        InventoryIssue issue = issueMapper.selectByIdForUpdate(id);
        if (issue == null)
        {
            throw new ServiceException("出库单不存在或已删除");
        }
        return issue;
    }

    private Site requireSite(Long siteId, String label)
    {
        Site site = siteId == null ? null : siteMapper.selectById(siteId);
        if (site == null)
        {
            throw new ServiceException(label + "不存在或已删除");
        }
        if (!SITE_ENABLED.equals(site.getStatus()))
        {
            throw new ServiceException(label + "【" + site.getSiteName() + "】已停用");
        }
        return site;
    }

    private Site requireSite(Map<Long, Site> cache, Long siteId, String label)
    {
        Site site = cache.get(siteId);
        if (site == null)
        {
            site = requireSite(siteId, label);
            cache.put(siteId, site);
        }
        return site;
    }

    private boolean isUnder(Site child, Site parent)
    {
        String parentPath = parent.getNodePath();
        String childPath = child.getNodePath();
        return parentPath != null && childPath != null && childPath.startsWith(parentPath);
    }
}
