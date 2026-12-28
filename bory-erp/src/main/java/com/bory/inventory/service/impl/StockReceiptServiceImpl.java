package com.bory.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.domain.StockReceiptItem;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.domain.dto.ReceiptPostRequest;
import com.bory.inventory.domain.vo.ReceiptValidationResultVO;
import com.bory.inventory.mapper.StockReceiptItemMapper;
import com.bory.inventory.mapper.StockReceiptMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.inventory.service.IStockReceiptService;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 仓库入库单服务实现
 * <p>
 * 单据保存时只落单据与明细，不动库存；过账时把明细翻译成 InboundCommand 交给
 * IInventoryPostingService，由台账服务统一完成批次、余额、流水三表写入。
 * 物料编码/名称/规格/与是否批次管控一律以物料主档为准，前端传值仅在主档缺失时兜底。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class StockReceiptServiceImpl implements IStockReceiptService
{
    /** 编码规则：仓库入库单 */
    private static final String RULE_STOCK_RECEIPT = "STOCK_RECEIPT";

    /** 台账单据类型：仓库入库单（流水定位与红冲共用同一类型串） */
    private static final String DOC_TYPE_STOCK_RECEIPT = "STOCK_RECEIPT";

    /** 入库类型：生产入库 / 退料入库 / 其他入库（采购入库不在本单据范围） */
    private static final Set<String> ALLOWED_RECEIPT_TYPES = Set.of("PRODUCTION", "RETURN", "OTHER");

    /** 单据状态 */
    private static final String DOC_DRAFT = "DRAFT";

    private static final String DOC_PENDING_AUDIT = "PENDING_AUDIT";

    private static final String DOC_AUDITED = "AUDITED";

    private static final String DOC_POSTED = "POSTED";

    private static final String DOC_CANCELLED = "CANCELLED";

    /** 单据状态：已红冲（仅 POSTED 可达；红字流水由台账引擎按 (STOCK_RECEIPT, id) 定位回退，0161） */
    private static final String DOC_REVERSED = "REVERSED";

    /** 地点状态：启用 */
    private static final String SITE_ENABLED = "ENABLED";

    /** 物料状态：正常 */
    private static final String MATERIAL_NORMAL = "0";

    /** 库存状态：待检 / 合格可用 */
    private static final String STOCK_IQC_PENDING = "IQC_PENDING";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    @Autowired
    private StockReceiptMapper receiptMapper;

    @Autowired
    private StockReceiptItemMapper receiptItemMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IInventoryPostingService postingService;

    @Override
    public IPage<StockReceipt> selectReceiptPage(Page<StockReceipt> page, StockReceipt query)
    {
        StockReceipt q = query == null ? new StockReceipt() : query;
        String postStatus = q.getPostStatus() == null ? null : q.getPostStatus().trim().toUpperCase(Locale.ROOT);
        LambdaQueryWrapper<StockReceipt> wrapper = new LambdaQueryWrapper<StockReceipt>()
                .like(StringUtils.hasText(q.getReceiptNo()), StockReceipt::getReceiptNo, q.getReceiptNo())
                .eq(StringUtils.hasText(q.getReceiptType()), StockReceipt::getReceiptType, q.getReceiptType())
                .eq(StringUtils.hasText(q.getDocStatus()), StockReceipt::getDocStatus, q.getDocStatus())
                .eq(q.getWarehouseSiteId() != null, StockReceipt::getWarehouseSiteId, q.getWarehouseSiteId())
                .like(StringUtils.hasText(q.getSourceDocNo()), StockReceipt::getSourceDocNo, q.getSourceDocNo())
                .ge(q.getBeginDate() != null, StockReceipt::getReceiptDate, q.getBeginDate())
                .le(q.getEndDate() != null, StockReceipt::getReceiptDate, q.getEndDate())
                .isNotNull("POSTED".equals(postStatus), StockReceipt::getPostedTime)
                .isNull("UNPOSTED".equals(postStatus), StockReceipt::getPostedTime)
                .orderByDesc(StockReceipt::getGmtCreate)
                .orderByDesc(StockReceipt::getId);
        return receiptMapper.selectPage(page, wrapper);
    }

    @Override
    public StockReceipt selectReceiptById(Long id)
    {
        StockReceipt receipt = receiptMapper.selectById(id);
        if (receipt == null)
        {
            throw new ServiceException("入库单不存在或已删除");
        }
        receipt.setItems(selectItems(id));
        return receipt;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createReceipt(StockReceipt receipt, String operator)
    {
        if (receipt == null)
        {
            throw new ServiceException("入库单不能为空");
        }
        ReceiptValidationResultVO result = validateReceipt(receipt);
        if (!result.isPassed())
        {
            throw new ServiceException("入库单校验未通过：" + String.join("；", result.getErrors()));
        }

        receipt.setId(null);
        receipt.setReceiptNo(businessCodeService.generate(RULE_STOCK_RECEIPT));
        if (receipt.getReceiptDate() == null)
        {
            receipt.setReceiptDate(LocalDate.now());
        }
        if (!StringUtils.hasText(receipt.getHandlerName()))
        {
            receipt.setHandlerName(operator);
        }
        receipt.setDocStatus(DOC_DRAFT);
        receipt.setTotalQty(sumBaseQty(receipt.getItems()));
        receipt.setPostedBy(null);
        receipt.setPostedTime(null);
        receipt.setPostRequestId(null);
        receipt.setCreateBy(operator);
        receipt.setUpdateBy(operator);
        receiptMapper.insert(receipt);
        saveItems(receipt.getId(), receipt.getItems(), operator);
        return receipt.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateReceipt(StockReceipt receipt, String operator)
    {
        if (receipt == null || receipt.getId() == null)
        {
            throw new ServiceException("入库单ID不能为空");
        }
        StockReceipt existing = receiptMapper.selectByIdForUpdate(receipt.getId());
        if (existing == null)
        {
            throw new ServiceException("入库单不存在或已删除");
        }
        if (!DOC_DRAFT.equals(existing.getDocStatus()))
        {
            throw new ServiceException("仅草稿状态的入库单允许编辑，已提交单据请先撤回");
        }
        ReceiptValidationResultVO result = validateReceipt(receipt);
        if (!result.isPassed())
        {
            throw new ServiceException("入库单校验未通过：" + String.join("；", result.getErrors()));
        }

        // 单号与状态不接受前端改写；明细整单替换（草稿行物理删除，避免唯一键冲突）
        receipt.setReceiptNo(existing.getReceiptNo());
        receipt.setDocStatus(DOC_DRAFT);
        receipt.setTotalQty(sumBaseQty(receipt.getItems()));
        receipt.setUpdateBy(operator);
        receipt.setCreateBy(null);
        receiptMapper.updateById(receipt);
        receiptItemMapper.deleteByReceiptId(receipt.getId());
        saveItems(receipt.getId(), receipt.getItems(), operator);
    }

    @Override
    public ReceiptValidationResultVO validateReceipt(StockReceipt receipt)
    {
        ReceiptValidationResultVO result = new ReceiptValidationResultVO();
        if (receipt == null)
        {
            result.getErrors().add("入库单不能为空");
            result.setPassed(false);
            return result;
        }
        if (!ALLOWED_RECEIPT_TYPES.contains(receipt.getReceiptType()))
        {
            result.getErrors().add("入库类型只支持生产入库/退料入库/其他入库，采购入库请走采购收货单");
        }

        Site warehouse = null;
        if (receipt.getWarehouseSiteId() == null)
        {
            result.getErrors().add("入库仓库不能为空");
        }
        else
        {
            warehouse = siteMapper.selectById(receipt.getWarehouseSiteId());
            if (warehouse == null)
            {
                result.getErrors().add("所选入库仓库不存在或已删除");
            }
            else if (!SITE_ENABLED.equals(warehouse.getStatus()))
            {
                result.getErrors().add("所选入库仓库已停用");
            }
            else
            {
                receipt.setWarehouseName(warehouse.getSiteName());
            }
        }

        List<StockReceiptItem> items = receipt.getItems();
        if (items == null || items.isEmpty())
        {
            result.getErrors().add("入库明细不能为空");
        }
        else
        {
            validateItems(warehouse, items, result);
        }
        result.setPassed(result.getErrors().isEmpty());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitReceipt(Long id, String operator)
    {
        StockReceipt receipt = lockReceipt(id);
        if (!DOC_DRAFT.equals(receipt.getDocStatus()))
        {
            throw new ServiceException("仅草稿状态入库单可提交审核");
        }
        receipt.setItems(selectItems(id));
        ReceiptValidationResultVO result = validateReceipt(receipt);
        if (!result.isPassed())
        {
            throw new ServiceException("提交前校验未通过：" + String.join("；", result.getErrors()));
        }
        StockReceipt update = new StockReceipt();
        update.setId(id);
        update.setDocStatus(DOC_PENDING_AUDIT);
        update.setTotalQty(sumBaseQty(receipt.getItems()));
        update.setWarehouseName(receipt.getWarehouseName());
        update.setUpdateBy(operator);
        receiptMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditReceipt(Long id, String operator)
    {
        StockReceipt receipt = lockReceipt(id);
        if (!DOC_PENDING_AUDIT.equals(receipt.getDocStatus()))
        {
            throw new ServiceException("仅待审核状态入库单可执行审核");
        }
        StockReceipt update = new StockReceipt();
        update.setId(id);
        update.setDocStatus(DOC_AUDITED);
        update.setUpdateBy(operator);
        receiptMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postReceipt(Long id, ReceiptPostRequest postRequest, String operator)
    {
        StockReceipt receipt = lockReceipt(id);
        String requestId = postRequest != null && StringUtils.hasText(postRequest.getRequestId())
                ? postRequest.getRequestId() : "POST-" + id;

        if (DOC_POSTED.equals(receipt.getDocStatus()))
        {
            if (requestId.equals(receipt.getPostRequestId()))
            {
                // 幂等重放：同一次点击的重试直接返回成功，不重复加库存
                return 0;
            }
            throw new ServiceException("该入库单已完成过账，严禁重复过账");
        }
        if (!DOC_AUDITED.equals(receipt.getDocStatus()))
        {
            throw new ServiceException("仅已审核入库单允许过账，请先提交并完成审核");
        }

        receipt.setItems(selectItems(id));
        ReceiptValidationResultVO result = validateReceipt(receipt);
        if (!result.isPassed())
        {
            throw new ServiceException("过账前校验未通过：" + String.join("；", result.getErrors()));
        }

        int written = postingService.postInbound(buildCommand(receipt, operator));

        StockReceipt update = new StockReceipt();
        update.setId(id);
        update.setDocStatus(DOC_POSTED);
        update.setTotalQty(sumBaseQty(receipt.getItems()));
        update.setPostedBy(operator);
        update.setPostedTime(LocalDateTime.now());
        update.setPostRequestId(requestId);
        update.setUpdateBy(operator);
        receiptMapper.updateById(update);
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelReceipt(Long id, String operator)
    {
        StockReceipt receipt = lockReceipt(id);
        if (DOC_POSTED.equals(receipt.getDocStatus()))
        {
            throw new ServiceException("已过账入库单不允许直接作废，请走红冲流程回退库存");
        }
        if (DOC_CANCELLED.equals(receipt.getDocStatus()))
        {
            return 0;
        }
        StockReceipt update = new StockReceipt();
        update.setId(id);
        update.setDocStatus(DOC_CANCELLED);
        update.setUpdateBy(operator);
        receiptMapper.updateById(update);
        return 1;
    }

    /**
     * 红冲已过账入库单（0161）：按 (STOCK_RECEIPT, id) 定位原始入库流水写红字 OUT，
     * 余额与可用量逐行回退，主档置 REVERSED。
     * <p>
     * 状态机：仅 POSTED 允许红冲；已 REVERSED 幂等返回 0（不重复调引擎，引擎侧
     * REVERSE:原流水号 幂等键是第二道防线）；DRAFT/PENDING_AUDIT/AUDITED/CANCELLED
     * 未产生库存影响，走各自的作废语义，不与红冲混用。守卫（状态白名单、冻结拦截、
     * 可用量口径）与红字成本口径（沿用原始入库流水单价）全部收敛在台账引擎，
     * 本方法只负责锁单、状态判定与主档留痕。
     * </p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reverseReceipt(Long id, String operator)
    {
        StockReceipt receipt = lockReceipt(id);
        if (DOC_REVERSED.equals(receipt.getDocStatus()))
        {
            return 0;
        }
        if (!DOC_POSTED.equals(receipt.getDocStatus()))
        {
            throw new ServiceException("仅已过账入库单允许红冲，当前状态：" + receipt.getDocStatus()
                    + "；未过账单据请走作废流程");
        }

        // 引擎失败（结存不足/状态隔离/冻结命中）直接抛出，主档不落 REVERSED
        int written = postingService.reverseInbound(DOC_TYPE_STOCK_RECEIPT, id, operator);

        StockReceipt update = new StockReceipt();
        update.setId(id);
        update.setDocStatus(DOC_REVERSED);
        update.setUpdateBy(operator);
        update.setRemark(appendReverseTrail(receipt.getRemark(), operator, written));
        receiptMapper.updateById(update);
        return written;
    }

    /** 红冲审计留痕写入既有 remark 列（不新增列）：保留原备注，超长截断到列宽 500 */
    private String appendReverseTrail(String originalRemark, String operator, int written)
    {
        String trail = "已过账红冲：" + operator + " " + LocalDateTime.now()
                .withNano(0) + "，红字流水 " + written + " 条";
        String merged = StringUtils.hasText(originalRemark) ? originalRemark + "；" + trail : trail;
        return merged.length() > 500 ? merged.substring(merged.length() - 500) : merged;
    }

    /**
     * 明细行校验：主档快照、单位换算、批次管控、库区/库位层级全部在此收敛。
     * 校验同时把可推导字段（baseQty/baseUom/lotManaged/targetStockStatus）写回入参明细。
     */
    private void validateItems(Site warehouse, List<StockReceiptItem> items, ReceiptValidationResultVO result)
    {
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(
                items.stream().map(StockReceiptItem::getMaterialId).toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(
                items.stream().map(StockReceiptItem::getMaterialId)
                        .map(materials::get).filter(Objects::nonNull)
                        .map(Material::getBaseUnitId).toList());
        Map<Long, Site> siteCache = new HashMap<>();

        int index = 1;
        for (StockReceiptItem item : items)
        {
            if (item == null)
            {
                result.getErrors().add(String.format("第 %d 行：明细为空", index));
                index++;
                continue;
            }
            Material material = item.getMaterialId() == null ? null : materials.get(item.getMaterialId());
            if (item.getMaterialId() == null)
            {
                result.getErrors().add(String.format("第 %d 行：未选择物料", index));
            }
            else if (material == null)
            {
                result.getErrors().add(String.format("第 %d 行：物料不存在或已删除", index));
            }
            else if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                result.getErrors().add(String.format("第 %d 行：物料【%s】已停用或淘汰，不允许入库",
                        index, material.getMaterialCode()));
            }
            else
            {
                // 物料快照一律以主档为准，前端篡改无效
                item.setMaterialCode(material.getMaterialCode());
                item.setMaterialName(material.getMaterialName());
                item.setSpecModel(material.getSpecModel());
                item.setBaseUnitId(material.getBaseUnitId());
            }

            BigDecimal inputQty = item.getInputQty();
            if (inputQty == null || inputQty.signum() <= 0)
            {
                result.getErrors().add(String.format("第 %d 行：入库数量必须大于 0", index));
            }
            BigDecimal rate = item.getConversionRate() == null || item.getConversionRate().signum() <= 0
                    ? BigDecimal.ONE : item.getConversionRate();
            if (item.getConversionRate() != null && item.getConversionRate().signum() <= 0)
            {
                result.getErrors().add(String.format("第 %d 行：单位换算系数必须大于 0", index));
            }
            item.setConversionRate(rate);
            if (inputQty != null && inputQty.signum() > 0)
            {
                item.setBaseQty(inputQty.multiply(rate).setScale(6, RoundingMode.HALF_UP));
            }

            // 批次管控以物料主档 is_batch 为准；不管控物料批次号清空，保证余额维度一致
            int lotManaged = material != null && "1".equals(material.getIsBatch()) ? 1 : 0;
            item.setLotManaged(lotManaged);
            if (lotManaged == 1)
            {
                if (!StringUtils.hasText(item.getLotNo()))
                {
                    result.getErrors().add(String.format("第 %d 行：物料启用批次管理，必须填写批次号", index));
                }
                else
                {
                    item.setLotNo(item.getLotNo().trim());
                }
            }
            else
            {
                item.setLotNo("");
            }

            int iqcRequired = Integer.valueOf(1).equals(item.getIqcRequired()) ? 1 : 0;
            item.setIqcRequired(iqcRequired);
            item.setTargetStockStatus(iqcRequired == 1 ? STOCK_IQC_PENDING : STOCK_AVAILABLE);
            if (iqcRequired == 1)
            {
                result.getWarnings().add(String.format("第 %d 行：需品质检验，过账后进入[待检]库存", index));
            }

            String baseUom = material != null && material.getBaseUnitId() != null
                    ? unitNames.get(material.getBaseUnitId()) : null;
            if (!StringUtils.hasText(baseUom))
            {
                baseUom = StringUtils.hasText(item.getInputUom()) ? item.getInputUom() : item.getBaseUom();
            }
            if (!StringUtils.hasText(baseUom))
            {
                result.getErrors().add(String.format("第 %d 行：基本单位缺失，请先维护物料的计量单位", index));
            }
            else
            {
                item.setBaseUom(baseUom);
            }
            if (!StringUtils.hasText(item.getInputUom()))
            {
                item.setInputUom(baseUom);
            }

            Site zone = null;
            if (item.getZoneSiteId() == null)
            {
                result.getErrors().add(String.format("第 %d 行：目标库区不能为空", index));
            }
            else
            {
                zone = loadSite(siteCache, item.getZoneSiteId());
                if (!isEnabled(zone))
                {
                    result.getErrors().add(String.format("第 %d 行：目标库区不存在或已停用", index));
                    zone = null;
                }
                else if (warehouse != null && !isUnder(zone, warehouse))
                {
                    result.getErrors().add(String.format("第 %d 行：库区【%s】不属于所选入库仓库",
                            index, zone.getSiteName()));
                    zone = null;
                }
            }

            if (item.getLocationSiteId() == null)
            {
                result.getErrors().add(String.format("第 %d 行：目标库位不能为空", index));
            }
            else
            {
                Site location = loadSite(siteCache, item.getLocationSiteId());
                if (!isEnabled(location))
                {
                    result.getErrors().add(String.format("第 %d 行：目标库位不存在或已停用", index));
                }
                else if (zone != null && !isUnder(location, zone))
                {
                    result.getErrors().add(String.format("第 %d 行：库位【%s】不属于所选库区",
                            index, location.getSiteName()));
                }
            }
            index++;
        }
    }

    /** 明细翻译为台账命令：数量取基本单位，单位换算已在保存时完成 */
    private InboundCommand buildCommand(StockReceipt receipt, String operator)
    {
        InboundCommand command = new InboundCommand();
        command.setDocType(DOC_TYPE_STOCK_RECEIPT);
        command.setDocId(receipt.getId());
        command.setDocNo(receipt.getReceiptNo());
        command.setBizType("RECEIPT");
        command.setSourceDocNo(receipt.getSourceDocNo());
        command.setSupplierId(receipt.getSupplierId());
        command.setWarehouseSiteId(receipt.getWarehouseSiteId());
        command.setBizDate(receipt.getReceiptDate());
        command.setOperator(operator);
        for (StockReceiptItem item : receipt.getItems())
        {
            InboundLine line = new InboundLine();
            line.setLineNo(item.getLineNo());
            line.setDocLineId(item.getId());
            line.setMaterialId(item.getMaterialId());
            line.setMaterialCode(item.getMaterialCode());
            line.setMaterialName(item.getMaterialName());
            line.setSpecModel(item.getSpecModel());
            line.setBaseUnitId(item.getBaseUnitId());
            line.setBaseUom(item.getBaseUom());
            line.setQty(item.getBaseQty());
            line.setZoneSiteId(item.getZoneSiteId());
            line.setLocationSiteId(item.getLocationSiteId());
            line.setLotNo(item.getLotNo());
            line.setSupplierLotNo(item.getSupplierLotNo());
            line.setProductionDate(item.getProductionDate());
            line.setExpiryDate(item.getExpiryDate());
            line.setIqcRequired(Integer.valueOf(1).equals(item.getIqcRequired()));
            line.setUnitCost(item.getUnitPriceTaxExcl());
            command.getLines().add(line);
        }
        return command;
    }

    private void saveItems(Long receiptId, List<StockReceiptItem> items, String operator)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        int lineNo = 1;
        for (StockReceiptItem item : items)
        {
            item.setId(null);
            item.setReceiptId(receiptId);
            item.setLineNo(lineNo++);
            item.setCreateBy(operator);
            item.setUpdateBy(operator);
            receiptItemMapper.insert(item);
        }
    }

    private List<StockReceiptItem> selectItems(Long receiptId)
    {
        return receiptItemMapper.selectList(new LambdaQueryWrapper<StockReceiptItem>()
                .eq(StockReceiptItem::getReceiptId, receiptId)
                .orderByAsc(StockReceiptItem::getLineNo)
                .orderByAsc(StockReceiptItem::getId));
    }

    /** 状态流转统一先锁单：并发提交/过账串行化，避免同一单据被写两次 */
    private StockReceipt lockReceipt(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("入库单ID不能为空");
        }
        StockReceipt receipt = receiptMapper.selectByIdForUpdate(id);
        if (receipt == null)
        {
            throw new ServiceException("入库单不存在或已删除");
        }
        return receipt;
    }

    private BigDecimal sumBaseQty(List<StockReceiptItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return BigDecimal.ZERO.setScale(6);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (StockReceiptItem item : items)
        {
            total = total.add(item.getBaseQty() == null ? BigDecimal.ZERO : item.getBaseQty());
        }
        return total.setScale(6, RoundingMode.HALF_UP);
    }

    private Site loadSite(Map<Long, Site> cache, Long siteId)
    {
        if (cache.containsKey(siteId))
        {
            return cache.get(siteId);
        }
        Site site = siteMapper.selectById(siteId);
        cache.put(siteId, site);
        return site;
    }

    private boolean isEnabled(Site site)
    {
        return site != null && SITE_ENABLED.equals(site.getStatus());
    }

    /** 物化路径前缀判定父子关系，要求子节点路径以父节点路径开头且不是同一节点 */
    private boolean isUnder(Site child, Site parent)
    {
        return child != null && parent != null
                && StringUtils.hasText(child.getNodePath()) && StringUtils.hasText(parent.getNodePath())
                && !child.getId().equals(parent.getId())
                && child.getNodePath().startsWith(parent.getNodePath());
    }
}
