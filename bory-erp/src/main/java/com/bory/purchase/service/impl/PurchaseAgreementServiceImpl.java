package com.bory.purchase.service.impl;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.AgreementChange;
import com.bory.purchase.domain.AgreementItem;
import com.bory.purchase.mapper.AgreementChangeMapper;
import com.bory.purchase.mapper.AgreementItemMapper;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.purchase.service.IPurchaseAgreementService;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * 厂商合约 Service 实现
 * <p>
 * 单号与状态机是服务端独占的两件事：合约号由编码中心 AGREEMENT 规则发号（新增/修改均忽略入参），
 * 状态只允许按 DRAFT → PENDING_APPROVAL → APPROVED → ACTIVE（↔ PAUSED）→ TERMINATED 流转，
 * 每次流转都写一条 agreement_change 留痕。物料范围全量替换时保留物料编码/名称/规格快照。
 * 版本链（BORY-12-0154）：新建显式 version_no=1、parent_id=null；草稿/待审核的实质条款变更
 * 行内 version_no+1 并写条款级前后值留痕。「新增版本行 + parent_id 回链 + 旧行留档」
 * 受 uk_agreement_no 单列唯一键限制需先调整唯一键（DDL），本批未实施，见修复记录留档结论。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class PurchaseAgreementServiceImpl implements IPurchaseAgreementService
{
    /** 编码规则：厂商合约 */
    private static final String RULE_AGREEMENT = "AGREEMENT";

    /** 编码规则：合约变更 */
    private static final String RULE_CHANGE = "AGREEMENT_CHANGE";

    private static final String STATUS_DRAFT = "DRAFT";

    private static final String STATUS_PENDING = "PENDING_APPROVAL";

    private static final String STATUS_APPROVED = "APPROVED";

    private static final String STATUS_ACTIVE = "ACTIVE";

    private static final String STATUS_PAUSED = "PAUSED";

    private static final String STATUS_TERMINATED = "TERMINATED";

    private static final String STATUS_EXPIRED = "EXPIRED";

    private static final String DEFAULT_TYPE = "FRAMEWORK";

    private static final String DEFAULT_CURRENCY = "CNY";

    /** agreement_change.change_reason 列宽 varchar(500)，写库前截断保护 */
    private static final int REASON_MAX_LENGTH = 500;

    /** 参与版本链留痕的条款字段：字段名 → 中文标签（留痕摘要用） */
    private static final Map<String, String> CHANGE_LABELS = createChangeLabels();

    private static final Logger log = LoggerFactory.getLogger(PurchaseAgreementServiceImpl.class);

    @Autowired
    private AgreementMapper agreementMapper;

    @Autowired
    private AgreementItemMapper agreementItemMapper;

    @Autowired
    private AgreementChangeMapper agreementChangeMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public IPage<Agreement> selectAgreementPage(Page<Agreement> page, Agreement query)
    {
        LambdaQueryWrapper<Agreement> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(query.getAgreementNo()), Agreement::getAgreementNo, query.getAgreementNo())
                .like(StringUtils.isNotEmpty(query.getAgreementName()), Agreement::getAgreementName, query.getAgreementName())
                .eq(query.getSupplierId() != null, Agreement::getSupplierId, query.getSupplierId())
                .eq(StringUtils.isNotEmpty(query.getAgreementType()), Agreement::getAgreementType, query.getAgreementType())
                .eq(StringUtils.isNotEmpty(query.getStatus()), Agreement::getStatus, query.getStatus())
                .ge(query.getEffectiveDate() != null, Agreement::getEffectiveDate, query.getEffectiveDate())
                .orderByDesc(Agreement::getGmtCreate);
        IPage<Agreement> result = agreementMapper.selectPage(page, wrapper);
        fillAgreementDisplay(result.getRecords());
        return result;
    }

    @Override
    public Agreement selectAgreementById(Long id)
    {
        Agreement agreement = agreementMapper.selectById(id);
        if (agreement == null)
        {
            throw new ServiceException("厂商合约不存在或已删除");
        }
        fillAgreementDisplay(List.of(agreement));
        agreement.setItems(selectItems(id));
        agreement.setChanges(selectChanges(id));
        return agreement;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAgreement(Agreement agreement)
    {
        validateAgreement(agreement);
        agreement.setId(null);
        agreement.setAgreementNo(businessCodeService.generate(RULE_AGREEMENT));
        agreement.setStatus(STATUS_DRAFT);
        agreement.setVersionNo(1);
        agreement.setParentId(null);
        if (StringUtils.isEmpty(agreement.getAgreementType()))
        {
            agreement.setAgreementType(DEFAULT_TYPE);
        }
        if (StringUtils.isEmpty(agreement.getCurrency()))
        {
            agreement.setCurrency(DEFAULT_CURRENCY);
        }
        agreementMapper.insert(agreement);
        syncItems(agreement);
        return agreement.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAgreement(Agreement agreement)
    {
        updateAgreement(agreement, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAgreement(Agreement agreement, String reason)
    {
        Agreement exists = requireAgreement(agreement.getId());
        requireEditable(exists);
        validateAgreement(agreement);
        // 编号/状态/版本由服务端维护，不接受前端改写
        agreement.setAgreementNo(exists.getAgreementNo());
        agreement.setStatus(exists.getStatus());
        agreement.setParentId(exists.getParentId());
        int versionFrom = exists.getVersionNo() == null ? 1 : exists.getVersionNo();
        List<AgreementItem> oldItems = agreementItemMapper.selectList(
                new LambdaQueryWrapper<AgreementItem>().eq(AgreementItem::getAgreementId, agreement.getId()));
        Map<String, Object> beforeDiff = new LinkedHashMap<>();
        Map<String, Object> afterDiff = new LinkedHashMap<>();
        collectClauseDiff(exists, agreement, oldItems, beforeDiff, afterDiff);
        boolean substantive = !afterDiff.isEmpty();
        // 实质条款变更：版本链行内推进（同行为当前版本，历史条款值由 agreement_change 承载；
        // 旧版本行留档需调整 uk_agreement_no，属 DDL 范围，本批不做）
        agreement.setVersionNo(substantive ? versionFrom + 1 : versionFrom);
        agreementMapper.updateById(agreement);
        syncItems(agreement);
        if (substantive)
        {
            beforeDiff.put("versionNo", versionFrom);
            afterDiff.put("versionNo", versionFrom + 1);
            writeContentChange(agreement, exists.getStatus(), beforeDiff, afterDiff, reason);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAgreements(Long[] ids)
    {
        for (Long id : ids)
        {
            Agreement agreement = requireAgreement(id);
            if (!STATUS_DRAFT.equals(agreement.getStatus()))
            {
                throw new ServiceException("合约 " + agreement.getAgreementNo() + " 非草稿状态，不允许删除");
            }
            agreementItemMapper.delete(new LambdaQueryWrapper<AgreementItem>().eq(AgreementItem::getAgreementId, id));
            agreementMapper.deleteById(id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeAgreementStatus(Long id, String action, String reason)
    {
        Agreement agreement = requireAgreement(id);
        String from = agreement.getStatus();
        String to = nextStatus(from, action);
        if (STATUS_ACTIVE.equals(to))
        {
            requireUsableItems(agreement);
        }
        agreement.setStatus(to);
        agreementMapper.updateById(agreement);
        writeChange(agreement, action, from, to, reason);
    }

    @Override
    public List<AgreementChange> selectChanges(Long agreementId)
    {
        List<AgreementChange> changes = agreementChangeMapper.selectList(
                new LambdaQueryWrapper<AgreementChange>()
                        .eq(AgreementChange::getAgreementId, agreementId)
                        .orderByDesc(AgreementChange::getGmtCreate));
        if (!changes.isEmpty())
        {
            Agreement agreement = agreementMapper.selectById(agreementId);
            for (AgreementChange change : changes)
            {
                if (agreement != null)
                {
                    change.setAgreementNo(agreement.getAgreementNo());
                    change.setAgreementName(agreement.getAgreementName());
                    change.setAgreementEffectiveDate(agreement.getEffectiveDate());
                }
            }
        }
        return changes;
    }

    /**
     * 状态机：只允许相邻流转，越级直接拒绝
     */
    private String nextStatus(String from, String action)
    {
        return switch (action == null ? "" : action)
        {
            case "submit" -> requireState(from, STATUS_DRAFT, "只有草稿合约可以提交审批", STATUS_PENDING);
            case "approve" -> requireState(from, STATUS_PENDING, "只有待审核合约可以批准", STATUS_APPROVED);
            case "reject" -> requireState(from, STATUS_PENDING, "只有待审核合约可以驳回", STATUS_DRAFT);
            case "activate" -> STATUS_PAUSED.equals(from) ? STATUS_ACTIVE
                    : requireState(from, STATUS_APPROVED, "只有已批准合约可以生效", STATUS_ACTIVE);
            case "pause" -> requireState(from, STATUS_ACTIVE, "只有生效中合约可以暂停", STATUS_PAUSED);
            case "resume" -> requireState(from, STATUS_PAUSED, "只有已暂停合约可以恢复", STATUS_ACTIVE);
            case "terminate" -> requireTerminable(from);
            default -> throw new ServiceException("不支持的状态操作：" + action);
        };
    }

    /**
     * 终止仅适用于已批准/生效中/已暂停的合约：
     * 草稿应直接删除，待审核应先驳回，已过期/已终止不得再终止。
     */
    private String requireTerminable(String from)
    {
        if (STATUS_TERMINATED.equals(from))
        {
            throw new ServiceException("合约已终止，不能重复终止");
        }
        if (STATUS_EXPIRED.equals(from))
        {
            throw new ServiceException("合约已过期，不能终止");
        }
        if (!STATUS_APPROVED.equals(from) && !STATUS_ACTIVE.equals(from) && !STATUS_PAUSED.equals(from))
        {
            throw new ServiceException("仅已批准/生效中/已暂停的合约允许终止，草稿请删除、待审核请驳回");
        }
        return STATUS_TERMINATED;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireOverdueAgreements()
    {
        LocalDate today = LocalDate.now();
        List<Agreement> overdue = agreementMapper.selectList(new LambdaQueryWrapper<Agreement>()
                .in(Agreement::getStatus, STATUS_ACTIVE, STATUS_PAUSED)
                .lt(Agreement::getExpiryDate, today));
        int count = 0;
        for (Agreement agreement : overdue)
        {
            String from = agreement.getStatus();
            Agreement update = new Agreement();
            update.setId(agreement.getId());
            update.setStatus(STATUS_EXPIRED);
            agreementMapper.updateById(update);
            writeChange(agreement, "expire", from, STATUS_EXPIRED,
                    "系统自动过期：合约有效期至 " + agreement.getExpiryDate(), 0L);
            count++;
        }
        return count;
    }

    private String requireState(String from, String expected, String message, String to)
    {
        if (!expected.equals(from))
        {
            throw new ServiceException(message);
        }
        return to;
    }

    /**
     * 生效前校验：至少一条生效物料，且当天落在合约有效期内
     */
    private void requireUsableItems(Agreement agreement)
    {
        LocalDate today = LocalDate.now();
        if (today.isBefore(agreement.getEffectiveDate()) || today.isAfter(agreement.getExpiryDate()))
        {
            throw new ServiceException("当前日期不在合约有效期内，不能生效");
        }
        Long count = agreementItemMapper.selectCount(new LambdaQueryWrapper<AgreementItem>()
                .eq(AgreementItem::getAgreementId, agreement.getId())
                .eq(AgreementItem::getItemStatus, "ACTIVE"));
        if (count == null || count == 0)
        {
            throw new ServiceException("合约未维护生效中的物料范围，不能生效");
        }
    }

    /**
     * 写一条变更留痕（状态流转也记）
     */
    private void writeChange(Agreement agreement, String action, String from, String to, String reason)
    {
        writeChange(agreement, action, from, to, reason, SecurityUtils.getUserId());
    }

    private void writeChange(Agreement agreement, String action, String from, String to, String reason,
            Long operatorId)
    {
        AgreementChange change = new AgreementChange();
        change.setChangeNo(businessCodeService.generate(RULE_CHANGE));
        change.setAgreementId(agreement.getId());
        change.setChangeType(changeTypeOf(action));
        change.setBeforeData(toJson(clauseSnapshot(agreement, from), agreement, action, "beforeData"));
        change.setAfterData(toJson(clauseSnapshot(agreement, to), agreement, action, "afterData"));
        change.setChangeReason(truncateReason(StringUtils.isNotEmpty(reason) ? reason : "状态流转：" + describe(action)));
        change.setStatus("APPROVED");
        if ("approve".equals(action))
        {
            change.setApproveBy(operatorId);
            change.setApproveTime(new Date());
        }
        else
        {
            change.setApplyBy(operatorId);
            change.setApplyTime(new Date());
        }
        agreementChangeMapper.insert(change);
    }

    /**
     * 状态流转留痕快照：除状态外带 version_no 与关键条款字段，保证「变更不只记状态」
     */
    private Map<String, Object> clauseSnapshot(Agreement agreement, String status)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("status", status);
        snapshot.put("versionNo", agreement.getVersionNo() == null ? 1 : agreement.getVersionNo());
        if (agreement.getEffectiveDate() != null)
        {
            snapshot.put("effectiveDate", agreement.getEffectiveDate().toString());
        }
        if (agreement.getExpiryDate() != null)
        {
            snapshot.put("expiryDate", agreement.getExpiryDate().toString());
        }
        if (StringUtils.isNotEmpty(agreement.getCurrency()))
        {
            snapshot.put("currency", agreement.getCurrency());
        }
        return snapshot;
    }

    /**
     * 条款级变更留痕：before_data/after_data 只记被改字段（外加 status/versionNo），
     * change_type 按 VALIDITY &gt; PAYMENT &gt; ITEMS &gt; TERMS 优先级归类
     */
    private void writeContentChange(Agreement agreement, String status, Map<String, Object> beforeDiff,
            Map<String, Object> afterDiff, String reason)
    {
        AgreementChange change = new AgreementChange();
        change.setChangeNo(businessCodeService.generate(RULE_CHANGE));
        change.setAgreementId(agreement.getId());
        change.setChangeType(classifyChangeType(afterDiff.keySet()));
        change.setBeforeData(toJson(withStatus(beforeDiff, status), agreement, "content", "beforeData"));
        change.setAfterData(toJson(withStatus(afterDiff, status), agreement, "content", "afterData"));
        String autoReason = "条款变更：" + describeChanges(afterDiff.keySet());
        change.setChangeReason(truncateReason(StringUtils.isNotEmpty(reason) ? reason : autoReason));
        change.setStatus("APPROVED");
        change.setApplyBy(SecurityUtils.getUserId());
        change.setApplyTime(new Date());
        agreementChangeMapper.insert(change);
    }

    private Map<String, Object> withStatus(Map<String, Object> diff, String status)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("status", status);
        payload.putAll(diff);
        return payload;
    }

    /**
     * 逐字段对比新旧条款（含物料范围指纹），差异写入 before/after 两个有序 Map。
     * 与 MyBatis-Plus updateById 的 null 字段不更新语义一致：新值为 null 视为未提交、不算变更。
     */
    private void collectClauseDiff(Agreement before, Agreement after, List<AgreementItem> oldItems,
            Map<String, Object> beforeDiff, Map<String, Object> afterDiff)
    {
        diffField(beforeDiff, afterDiff, "agreementName", before.getAgreementName(), after.getAgreementName());
        diffField(beforeDiff, afterDiff, "agreementType", before.getAgreementType(), after.getAgreementType());
        diffField(beforeDiff, afterDiff, "supplierId", before.getSupplierId(), after.getSupplierId());
        diffField(beforeDiff, afterDiff, "externalContractNo", before.getExternalContractNo(), after.getExternalContractNo());
        diffField(beforeDiff, afterDiff, "signedDate", before.getSignedDate(), after.getSignedDate());
        diffField(beforeDiff, afterDiff, "effectiveDate", before.getEffectiveDate(), after.getEffectiveDate());
        diffField(beforeDiff, afterDiff, "expiryDate", before.getExpiryDate(), after.getExpiryDate());
        diffField(beforeDiff, afterDiff, "buyerUserId", before.getBuyerUserId(), after.getBuyerUserId());
        diffField(beforeDiff, afterDiff, "currency", before.getCurrency(), after.getCurrency());
        diffField(beforeDiff, afterDiff, "paymentTerms", before.getPaymentTerms(), after.getPaymentTerms());
        diffField(beforeDiff, afterDiff, "freightPay", before.getFreightPay(), after.getFreightPay());
        diffField(beforeDiff, afterDiff, "deliveryTerms", before.getDeliveryTerms(), after.getDeliveryTerms());
        diffField(beforeDiff, afterDiff, "taxType", before.getTaxType(), after.getTaxType());
        if (!sameDecimal(before.getTaxRate(), after.getTaxRate()))
        {
            beforeDiff.put("taxRate", before.getTaxRate());
            afterDiff.put("taxRate", after.getTaxRate());
        }
        diffField(beforeDiff, afterDiff, "remark", before.getRemark(), after.getRemark());
        diffField(beforeDiff, afterDiff, "items", itemsFingerprint(oldItems), itemsFingerprint(after.getItems()));
    }

    private void diffField(Map<String, Object> beforeDiff, Map<String, Object> afterDiff,
            String key, Object oldValue, Object newValue)
    {
        if (newValue == null)
        {
            return;
        }
        if (!Objects.equals(oldValue, newValue))
        {
            beforeDiff.put(key, oldValue);
            afterDiff.put(key, newValue);
        }
    }

    private boolean sameDecimal(BigDecimal left, BigDecimal right)
    {
        if (left == null || right == null)
        {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    /**
     * 物料范围指纹：materialId:状态 排序拼接（行级有效期调整属低频，随头条款一并复核）
     */
    private String itemsFingerprint(List<AgreementItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return "";
        }
        Set<String> keys = new TreeSet<>();
        for (AgreementItem item : items)
        {
            String status = StringUtils.isNotEmpty(item.getItemStatus()) ? item.getItemStatus() : "ACTIVE";
            keys.add(item.getMaterialId() + ":" + status);
        }
        return String.join(",", keys);
    }

    private String classifyChangeType(Set<String> changedKeys)
    {
        if (changedKeys.contains("effectiveDate") || changedKeys.contains("expiryDate"))
        {
            return "VALIDITY";
        }
        if (changedKeys.contains("currency") || changedKeys.contains("paymentTerms")
                || changedKeys.contains("freightPay") || changedKeys.contains("taxType")
                || changedKeys.contains("taxRate"))
        {
            return "PAYMENT";
        }
        if (changedKeys.contains("items"))
        {
            return "ITEMS";
        }
        return "TERMS";
    }

    private String describeChanges(Set<String> changedKeys)
    {
        List<String> labels = new ArrayList<>(changedKeys.size());
        for (String key : changedKeys)
        {
            labels.add(CHANGE_LABELS.getOrDefault(key, key));
        }
        return String.join("、", labels);
    }

    private static Map<String, String> createChangeLabels()
    {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("agreementName", "合约名称");
        labels.put("agreementType", "合约类型");
        labels.put("supplierId", "供应商");
        labels.put("externalContractNo", "商务合同号");
        labels.put("signedDate", "签署日期");
        labels.put("effectiveDate", "有效期起");
        labels.put("expiryDate", "有效期止");
        labels.put("buyerUserId", "采购负责人");
        labels.put("currency", "币别");
        labels.put("paymentTerms", "付款条件");
        labels.put("freightPay", "运费承担");
        labels.put("deliveryTerms", "交货条件");
        labels.put("taxType", "税别");
        labels.put("taxRate", "税率");
        labels.put("remark", "备注");
        labels.put("items", "物料范围");
        labels.put("versionNo", "版本号");
        return Map.copyOf(labels);
    }

    private static String truncateReason(String text)
    {
        if (text == null || text.length() <= REASON_MAX_LENGTH)
        {
            return text;
        }
        return text.substring(0, REASON_MAX_LENGTH);
    }

    /**
     * 快照序列化：before_data/after_data 为 json 列，非法 JSON 会让留痕 insert 报错、
     * 连带回滚业务操作——降级为空对象快照远好于丢一次业务成功。
     * 非 Spring 上下文（如单测直接 new）无注入时用共享默认实例兜底。
     */
    private static final ObjectMapper DEFAULT_MAPPER = new ObjectMapper();

    private String toJson(Map<String, Object> payload, Agreement agreement, String scene, String snapshotName)
    {
        try
        {
            ObjectMapper mapper = objectMapper != null ? objectMapper : DEFAULT_MAPPER;
            return mapper.writeValueAsString(payload);
        }
        catch (Exception e)
        {
            log.warn("合约变更留痕序列化失败，按空快照记录：agreementId={}, agreementNo={}, scene={}, snapshot={}",
                    agreement.getId(), agreement.getAgreementNo(), scene, snapshotName, e);
            return "{}";
        }
    }

    private String changeTypeOf(String action)
    {
        if ("terminate".equals(action))
        {
            return "TERMINATE";
        }
        if ("expire".equals(action))
        {
            return "VALIDITY";
        }
        return "TERMS";
    }

    private String describe(String action)
    {
        return switch (action == null ? "" : action)
        {
            case "submit" -> "提交审批";
            case "approve" -> "批准";
            case "reject" -> "驳回";
            case "activate" -> "生效";
            case "pause" -> "暂停";
            case "resume" -> "恢复";
            case "terminate" -> "终止";
            case "expire" -> "自动过期";
            default -> action;
        };
    }

    /**
     * 物料范围全量替换：旧行逻辑删，新行按物料主档补快照
     */
    private void syncItems(Agreement agreement)
    {
        List<AgreementItem> items = agreement.getItems();
        agreementItemMapper.delete(new LambdaQueryWrapper<AgreementItem>()
                .eq(AgreementItem::getAgreementId, agreement.getId()));
        if (items == null || items.isEmpty())
        {
            return;
        }
        Set<Long> seen = new HashSet<>();
        for (AgreementItem item : items)
        {
            if (item.getMaterialId() == null)
            {
                throw new ServiceException("合约物料不能为空");
            }
            if (!seen.add(item.getMaterialId()))
            {
                throw new ServiceException("同一物料在合约中只能出现一次");
            }
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(seen);
        List<AgreementItem> rows = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++)
        {
            AgreementItem item = items.get(i);
            Material material = materials.get(item.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除：%d", i + 1, item.getMaterialId()));
            }
            LocalDate rowEffective = item.getEffectiveDate() != null ? item.getEffectiveDate() : agreement.getEffectiveDate();
            LocalDate rowExpiry = item.getExpiryDate() != null ? item.getExpiryDate() : agreement.getExpiryDate();
            if (rowEffective != null && rowExpiry != null && rowExpiry.isBefore(rowEffective))
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】失效日期 %s 不能早于生效日期 %s",
                        i + 1, material.getMaterialCode(), rowExpiry, rowEffective));
            }
            AgreementItem row = new AgreementItem();
            row.setAgreementId(agreement.getId());
            row.setMaterialId(item.getMaterialId());
            row.setMaterialCode(material.getMaterialCode());
            row.setMaterialName(material.getMaterialName());
            row.setSpecModel(material.getSpecModel());
            row.setItemStatus(StringUtils.isNotEmpty(item.getItemStatus()) ? item.getItemStatus() : "ACTIVE");
            row.setEffectiveDate(rowEffective);
            row.setExpiryDate(rowExpiry);
            row.setRemark(item.getRemark());
            rows.add(row);
        }
        for (AgreementItem row : rows)
        {
            agreementItemMapper.insert(row);
        }
    }

    private List<AgreementItem> selectItems(Long agreementId)
    {
        List<AgreementItem> items = agreementItemMapper.selectList(new LambdaQueryWrapper<AgreementItem>()
                .eq(AgreementItem::getAgreementId, agreementId)
                .orderByAsc(AgreementItem::getMaterialCode));
        if (!items.isEmpty())
        {
            Map<Long, Material> materials = materialInfoFiller.loadMaterials(
                    items.stream().map(AgreementItem::getMaterialId).collect(java.util.stream.Collectors.toSet()));
            for (AgreementItem item : items)
            {
                Material material = materials.get(item.getMaterialId());
                if (material != null)
                {
                    item.setBaseUnitId(material.getBaseUnitId());
                    item.setUnitName(material.getBaseUnitName());
                }
            }
        }
        return items;
    }

    /**
     * 列表页回填供应商名称与物料覆盖数
     */
    private void fillAgreementDisplay(List<Agreement> records)
    {
        if (records == null || records.isEmpty())
        {
            return;
        }
        Set<Long> agreementIds = new HashSet<>();
        Map<Long, Integer> counts = new HashMap<>();
        for (Agreement record : records)
        {
            agreementIds.add(record.getId());
        }
        QueryWrapper<AgreementItem> countWrapper = new QueryWrapper<>();
        countWrapper.select("agreement_id", "count(*) as cnt").in("agreement_id", agreementIds).groupBy("agreement_id");
        for (Map<String, Object> row : agreementItemMapper.selectMaps(countWrapper))
        {
            Object idValue = row.get("agreement_id");
            Object countValue = row.get("cnt");
            if (idValue != null && countValue != null)
            {
                counts.put(Long.valueOf(idValue.toString()), Integer.valueOf(countValue.toString()));
            }
        }
        for (Agreement record : records)
        {
            Supplier supplier = supplierService.selectSupplierById(record.getSupplierId());
            if (supplier != null)
            {
                record.setSupplierCode(supplier.getSupplierCode());
                record.setSupplierName(supplier.getSupplierName());
            }
            record.setItemCount(counts.getOrDefault(record.getId(), 0));
        }
    }

    private Agreement requireAgreement(Long id)
    {
        Agreement agreement = id == null ? null : agreementMapper.selectById(id);
        if (agreement == null)
        {
            throw new ServiceException("厂商合约不存在或已删除");
        }
        return agreement;
    }

    private void requireEditable(Agreement agreement)
    {
        if (!STATUS_DRAFT.equals(agreement.getStatus()) && !STATUS_PENDING.equals(agreement.getStatus()))
        {
            throw new ServiceException("只有草稿或待审核合约可以修改，已批准合约请走变更流程");
        }
    }

    private void validateAgreement(Agreement agreement)
    {
        if (agreement.getEffectiveDate() == null || agreement.getExpiryDate() == null)
        {
            throw new ServiceException("合约生效日期与终止日期不能为空");
        }
        if (agreement.getExpiryDate().isBefore(agreement.getEffectiveDate()))
        {
            throw new ServiceException(String.format("合约终止日期 %s 不能早于生效日期 %s",
                    agreement.getExpiryDate(), agreement.getEffectiveDate()));
        }
        if (agreement.getSupplierId() == null)
        {
            throw new ServiceException("合约供应商不能为空");
        }
    }
}
