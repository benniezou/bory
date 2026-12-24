package com.bory.scm.supplier.change.service.impl;

import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.CANCELLABLE_STATUSES;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.CHANGE_STATUSES;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.CHANGE_TYPES;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.EDITABLE_STATUSES;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.PERMISSION_REVIEW;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.PERMISSION_REVIEW_HIGH_RISK;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.REVIEWABLE_STATUSES;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.REVIEW_RESULTS;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.REVIEW_RESULT_APPROVED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.REVIEW_RESULT_REJECTED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.REVIEW_RESULT_RETURNED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.STATUS_APPLIED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.STATUS_APPROVED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.STATUS_CANCELLED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.STATUS_DRAFT;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.STATUS_REJECTED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.STATUS_RETURNED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.STATUS_SUBMITTED;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.TYPE_HIGH_RISK;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.TYPE_NORMAL;
import static com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants.canApply;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.change.constants.ScmSupplierChangeConstants;
import com.bory.scm.supplier.change.domain.ScmSupplierChange;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeItem;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeReview;
import com.bory.scm.supplier.change.dto.ScmSupplierChangeDtos;
import com.bory.scm.supplier.change.mapper.ScmSupplierChangeItemMapper;
import com.bory.scm.supplier.change.mapper.ScmSupplierChangeMapper;
import com.bory.scm.supplier.change.mapper.ScmSupplierChangeReviewMapper;
import com.bory.scm.supplier.change.service.IScmSupplierChangeService;
import com.bory.scm.supplier.change.support.ScmSupplierChangeValues;
import com.bory.scm.supplier.change.vo.ScmSupplierChangeVOs.ChangeVO;
import com.bory.scm.supplier.change.vo.ScmSupplierChangeVOs.ReviewVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.service.IScmSupplierMasterService;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.SupplierVO;

@Service
public class ScmSupplierChangeServiceImpl implements IScmSupplierChangeService
{
    private static final String NUMBER_RULE_CODE = "SCM_SUPPLIER_CHANGE";
    private static final int PROFILE_CHANGE_REASON_LIMIT = 500;

    private final ScmSupplierChangeMapper changeMapper;
    private final ScmSupplierChangeItemMapper itemMapper;
    private final ScmSupplierChangeReviewMapper reviewMapper;
    private final ScmSupplierMapper supplierMapper;
    private final IScmSupplierMasterService masterService;
    private final ScmNumberService numberService;

    public ScmSupplierChangeServiceImpl(ScmSupplierChangeMapper changeMapper,
            ScmSupplierChangeItemMapper itemMapper,
            ScmSupplierChangeReviewMapper reviewMapper,
            ScmSupplierMapper supplierMapper,
            IScmSupplierMasterService masterService,
            ScmNumberService numberService)
    {
        this.changeMapper = changeMapper;
        this.itemMapper = itemMapper;
        this.reviewMapper = reviewMapper;
        this.supplierMapper = supplierMapper;
        this.masterService = masterService;
        this.numberService = numberService;
    }

    @Override
    public IPage<ChangeVO> page(Page<ScmSupplierChange> page, ScmSupplierChangeDtos.ChangeQuery query)
    {
        ScmSupplierChangeDtos.ChangeQuery q = query == null
                ? new ScmSupplierChangeDtos.ChangeQuery() : query;
        LambdaQueryWrapper<ScmSupplierChange> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.like(ScmSupplierChange::getChangeCode, keyword);
        }
        if (q.getSupplierId() != null)
        {
            wrapper.eq(ScmSupplierChange::getSupplierId, q.getSupplierId());
        }
        String type = optionalOneOf(upperOrNull(q.getChangeType()), CHANGE_TYPES, "变更类型");
        if (type != null)
        {
            wrapper.eq(ScmSupplierChange::getChangeType, type);
        }
        String status = optionalOneOf(upperOrNull(q.getChangeStatus()), CHANGE_STATUSES, "变更状态");
        if (status != null)
        {
            wrapper.eq(ScmSupplierChange::getChangeStatus, status);
        }
        wrapper.orderByDesc(ScmSupplierChange::getCreatedAt);
        IPage<ScmSupplierChange> result = changeMapper.selectPage(page, wrapper);
        Page<ChangeVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream()
                .map(change -> ChangeVO.from(change, List.of())).toList());
        return voPage;
    }

    @Override
    public ChangeVO detail(Long changeId)
    {
        ScmSupplierChange change = requireChange(changeId);
        return toVO(change, nullToEmpty(itemMapper.selectByChangeId(changeId)));
    }

    @Override
    public List<ReviewVO> listReviews(Long changeId)
    {
        requireChange(changeId);
        List<ScmSupplierChangeReview> reviews = reviewMapper.selectByChangeId(changeId);
        if (reviews == null)
        {
            return List.of();
        }
        return reviews.stream().map(ReviewVO::from).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO create(ScmSupplierChangeDtos.ChangeSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("变更申请不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        PreparedChange prepared = validateRequest(request, true);
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(request.supplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierChange change = new ScmSupplierChange();
        change.setId(IdWorker.getId());
        change.setSupplierId(supplier.getId());
        change.setChangeType(prepared.changeType());
        change.setChangeStatus(STATUS_DRAFT);
        change.setBaseProfileVersion(supplier.getProfileVersion() == null ? 1 : supplier.getProfileVersion());
        change.setChangeReason(prepared.changeReason());
        change.setApplicantId(operatorId);
        change.setCreatedAt(now);
        change.setUpdatedAt(now);
        try
        {
            change.setChangeCode(numberService.next(NUMBER_RULE_CODE, change.getId()));
            changeMapper.insert(change);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("变更编号已存在，请重试", HttpStatus.CONFLICT);
        }
        List<ScmSupplierChangeItem> items = insertItems(change.getId(), prepared.items(), now);
        return toVO(change, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO update(Long changeId, ScmSupplierChangeDtos.ChangeSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("变更申请不能为空");
        }
        ScmSupplierChange change = lockChange(changeId);
        if (!EDITABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许修改变更申请");
        }
        if (request.supplierId() != null && !Objects.equals(request.supplierId(), change.getSupplierId()))
        {
            throw new ServiceException("变更申请所属供应商不允许修改");
        }
        PreparedChange prepared = validateRequest(request, false);
        LocalDateTime now = LocalDateTime.now();
        itemMapper.deleteByChangeId(change.getId());
        List<ScmSupplierChangeItem> items = insertItems(change.getId(), prepared.items(), now);
        change.setChangeType(prepared.changeType());
        change.setChangeReason(prepared.changeReason());
        change.setUpdatedAt(now);
        changeMapper.updateById(change);
        return toVO(change, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO submit(Long changeId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierChange change = lockChange(changeId);
        if (!EDITABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许提交变更申请");
        }
        List<ScmSupplierChangeItem> items = nullToEmpty(itemMapper.selectByChangeId(change.getId()));
        if (items.isEmpty())
        {
            throw new ServiceException("变更明细不能为空");
        }
        if (trimToNull(change.getChangeReason()) == null)
        {
            throw new ServiceException("变更原因不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        change.setChangeStatus(STATUS_SUBMITTED);
        change.setSubmittedAt(now);
        change.setUpdatedAt(now);
        changeMapper.updateById(change);
        return toVO(change, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO cancel(Long changeId, ScmSupplierChangeDtos.ChangeActionRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierChange change = lockChange(changeId);
        if (!CANCELLABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许取消变更申请");
        }
        LocalDateTime now = LocalDateTime.now();
        change.setChangeStatus(STATUS_CANCELLED);
        change.setUpdatedAt(now);
        changeMapper.updateById(change);
        return toVO(change, nullToEmpty(itemMapper.selectByChangeId(change.getId())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO review(Long changeId, ScmSupplierChangeDtos.ChangeReviewRequest request,
            Long reviewerId, Set<String> reviewerPermissions)
    {
        if (reviewerId == null)
        {
            throw new ServiceException("审核人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("审核请求不能为空");
        }
        ScmSupplierChange change = lockChange(changeId);
        if (!REVIEWABLE_STATUSES.contains(change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许审核变更申请");
        }
        if (TYPE_NORMAL.equals(change.getChangeType()))
        {
            throw new ServiceException("普通变更无需审核，可直接应用");
        }
        String result = upperOrNull(request.reviewResult());
        if (result == null || !REVIEW_RESULTS.contains(result))
        {
            throw new ServiceException("审核结果取值不合法：" + result);
        }
        Set<String> permissions = reviewerPermissions == null ? Set.of() : reviewerPermissions;
        boolean allowed = permissions.contains(PERMISSION_REVIEW)
                && (!TYPE_HIGH_RISK.equals(change.getChangeType())
                        || permissions.contains(PERMISSION_REVIEW_HIGH_RISK));
        if (!allowed)
        {
            throw new ServiceException("当前用户无权审核该变更申请", HttpStatus.FORBIDDEN);
        }
        Integer maxRound = reviewMapper.selectMaxRound(change.getId());
        int currentRound;
        if (STATUS_SUBMITTED.equals(change.getChangeStatus()))
        {
            currentRound = maxRound == null ? 1 : maxRound + 1;
        }
        else
        {
            currentRound = maxRound == null ? 1 : maxRound;
        }
        if (request.reviewRound() != null && request.reviewRound() != currentRound)
        {
            throw new ServiceException("审核轮次已变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierChangeReview review = new ScmSupplierChangeReview();
        review.setId(IdWorker.getId());
        review.setChangeId(change.getId());
        review.setReviewRound(currentRound);
        review.setReviewerId(reviewerId);
        review.setReviewResult(result);
        review.setReviewComment(trimToNull(request.reviewComment()));
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        try
        {
            reviewMapper.insert(review);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该变更申请审核轮次已处理，请刷新后重试", HttpStatus.CONFLICT);
        }
        if (REVIEW_RESULT_RETURNED.equals(result))
        {
            change.setChangeStatus(STATUS_RETURNED);
        }
        else if (REVIEW_RESULT_REJECTED.equals(result))
        {
            change.setChangeStatus(STATUS_REJECTED);
        }
        else if (REVIEW_RESULT_APPROVED.equals(result))
        {
            change.setChangeStatus(STATUS_APPROVED);
            change.setApprovedAt(now);
        }
        change.setUpdatedAt(now);
        changeMapper.updateById(change);
        return toVO(change, nullToEmpty(itemMapper.selectByChangeId(change.getId())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChangeVO apply(Long changeId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierChange change = lockChange(changeId);
        if (!canApply(change.getChangeType(), change.getChangeStatus()))
        {
            throw new ServiceException("当前状态不允许应用变更申请");
        }
        List<ScmSupplierChangeItem> items = nullToEmpty(itemMapper.selectByChangeId(change.getId()));
        if (items.isEmpty())
        {
            throw new ServiceException("变更明细不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(change.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        int currentVersion = supplier.getProfileVersion() == null ? 1 : supplier.getProfileVersion();
        if (!Objects.equals(currentVersion, change.getBaseProfileVersion()))
        {
            throw new ServiceException("供应商档案版本已变化，变更申请存在并发冲突，请重新发起变更",
                    HttpStatus.CONFLICT);
        }
        ScmSupplierMasterDtos.SaveRequest masterRequest = buildMasterRequest(supplier, items, change);
        SupplierVO updated = masterService.applyChange(supplier.getId(), masterRequest, change.getId(),
                operatorId);
        if (updated == null || updated.currentProfileVersionId() == null)
        {
            throw new ServiceException("应用变更后未返回新档案版本");
        }
        LocalDateTime now = LocalDateTime.now();
        change.setChangeStatus(STATUS_APPLIED);
        change.setAppliedProfileVersionId(updated.currentProfileVersionId());
        change.setAppliedAt(now);
        change.setUpdatedAt(now);
        changeMapper.updateById(change);
        return toVO(change, items);
    }

    private PreparedChange validateRequest(ScmSupplierChangeDtos.ChangeSaveRequest request, boolean requireSupplier)
    {
        String changeType = upperOrNull(request.changeType());
        if (changeType == null)
        {
            throw new ServiceException("变更类型不能为空");
        }
        requireOneOf(changeType, CHANGE_TYPES, "变更类型");
        String reason = trimToNull(request.changeReason());
        if (reason == null)
        {
            throw new ServiceException("变更原因不能为空");
        }
        List<ScmSupplierChangeDtos.ChangeItemInput> inputs = request.items();
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("变更明细不能为空");
        }
        Set<String> seenPaths = new HashSet<>();
        List<NormalizedItem> normalized = new ArrayList<>();
        for (ScmSupplierChangeDtos.ChangeItemInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("变更明细不能为空");
            }
            String fieldPath = ScmSupplierChangeValues.normalizeFieldPath(input.fieldPath());
            if (!seenPaths.add(fieldPath))
            {
                throw new ServiceException("变更明细字段路径重复：" + fieldPath);
            }
            String category = upperOrNull(input.changeCategory());
            if (category == null || !CHANGE_TYPES.contains(category))
            {
                throw new ServiceException("变更类别取值不合法：" + category);
            }
            if (ScmSupplierChangeConstants.severity(category) > ScmSupplierChangeConstants.severity(changeType))
            {
                throw new ServiceException("变更明细类别不能高于变更类型：" + category);
            }
            String oldValue = ScmSupplierChangeValues.normalizeJson(input.oldValue());
            String newValue = ScmSupplierChangeValues.normalizeJson(input.newValue());
            if (Objects.equals(oldValue, newValue))
            {
                throw new ServiceException("变更明细原值与新值不能相同：" + fieldPath);
            }
            normalized.add(new NormalizedItem(fieldPath, oldValue, newValue, category));
        }
        return new PreparedChange(changeType, reason, normalized);
    }

    private List<ScmSupplierChangeItem> insertItems(Long changeId, List<NormalizedItem> items,
            LocalDateTime now)
    {
        List<ScmSupplierChangeItem> entities = new ArrayList<>();
        for (NormalizedItem item : items)
        {
            ScmSupplierChangeItem entity = new ScmSupplierChangeItem();
            entity.setId(IdWorker.getId());
            entity.setChangeId(changeId);
            entity.setFieldPath(item.fieldPath());
            entity.setOldValue(item.oldValue());
            entity.setNewValue(item.newValue());
            entity.setChangeCategory(item.changeCategory());
            entity.setCreatedAt(now);
            itemMapper.insert(entity);
            entities.add(entity);
        }
        return entities;
    }

    private ScmSupplierMasterDtos.SaveRequest buildMasterRequest(ScmSupplier supplier,
            List<ScmSupplierChangeItem> items, ScmSupplierChange change)
    {
        Map<String, Object> changes = new HashMap<>();
        for (ScmSupplierChangeItem item : items)
        {
            String fieldPath = ScmSupplierChangeValues.normalizeFieldPath(item.getFieldPath());
            changes.put(fieldPath, ScmSupplierChangeValues.readValue(item.getNewValue()));
        }
        String reason = change.getChangeReason();
        if (reason != null && reason.length() > PROFILE_CHANGE_REASON_LIMIT)
        {
            reason = reason.substring(0, PROFILE_CHANGE_REASON_LIMIT);
        }
        return new ScmSupplierMasterDtos.SaveRequest(
                textField(changes, "supplierName", supplier.getSupplierName()),
                textField(changes, "supplierNameEn", supplier.getSupplierNameEn()),
                textField(changes, "supplierShortName", supplier.getSupplierShortName()),
                upperTextField(changes, "registrationCountryCode", supplier.getRegistrationCountryCode()),
                upperTextField(changes, "registrationType", supplier.getRegistrationType()),
                null,
                textField(changes, "legalRepresentative", supplier.getLegalRepresentative()),
                textField(changes, "registeredAddress", supplier.getRegisteredAddress()),
                textField(changes, "businessAddress", supplier.getBusinessAddress()),
                dateField(changes, "establishmentDate", supplier.getEstablishmentDate()),
                decimalField(changes, "registeredCapital", supplier.getRegisteredCapital()),
                upperTextField(changes, "registeredCapitalCurrency", supplier.getRegisteredCapitalCurrency()),
                textField(changes, "businessScope", supplier.getBusinessScope()),
                textField(changes, "remark", supplier.getRemark()),
                null,
                change.getBaseProfileVersion(),
                reason);
    }

    private String textField(Map<String, Object> changes, String field, String current)
    {
        if (!changes.containsKey(field))
        {
            return current;
        }
        Object value = changes.get(field);
        if (value == null)
        {
            return null;
        }
        if (value instanceof String text)
        {
            return trimToNull(text);
        }
        if (value instanceof Number || value instanceof Boolean)
        {
            return String.valueOf(value);
        }
        throw new ServiceException("变更明细字段格式不正确：" + field);
    }

    private String upperTextField(Map<String, Object> changes, String field, String current)
    {
        return upperOrNull(textField(changes, field, current));
    }

    private LocalDate dateField(Map<String, Object> changes, String field, LocalDate current)
    {
        if (!changes.containsKey(field))
        {
            return current;
        }
        Object value = changes.get(field);
        if (value == null)
        {
            return null;
        }
        if (!(value instanceof String text))
        {
            throw new ServiceException("变更明细字段格式不正确：" + field);
        }
        String trimmed = trimToNull(text);
        if (trimmed == null)
        {
            return null;
        }
        try
        {
            return LocalDate.parse(trimmed);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException("变更明细字段格式不正确：" + field);
        }
    }

    private BigDecimal decimalField(Map<String, Object> changes, String field, BigDecimal current)
    {
        if (!changes.containsKey(field))
        {
            return current;
        }
        Object value = changes.get(field);
        if (value == null)
        {
            return null;
        }
        try
        {
            if (value instanceof Number number)
            {
                return new BigDecimal(number.toString());
            }
            if (value instanceof String text)
            {
                String trimmed = trimToNull(text);
                return trimmed == null ? null : new BigDecimal(trimmed);
            }
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException("变更明细字段格式不正确：" + field);
        }
        throw new ServiceException("变更明细字段格式不正确：" + field);
    }

    private ScmSupplierChange requireChange(Long changeId)
    {
        if (changeId == null)
        {
            throw new ServiceException("变更申请ID不能为空");
        }
        ScmSupplierChange change = changeMapper.selectById(changeId);
        if (change == null)
        {
            throw new ServiceException("变更申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return change;
    }

    private ScmSupplierChange lockChange(Long changeId)
    {
        if (changeId == null)
        {
            throw new ServiceException("变更申请ID不能为空");
        }
        ScmSupplierChange change = changeMapper.selectByIdForUpdate(changeId);
        if (change == null)
        {
            throw new ServiceException("变更申请不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return change;
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private static <T> List<T> nullToEmpty(List<T> list)
    {
        return list == null ? List.of() : list;
    }

    private static ChangeVO toVO(ScmSupplierChange change, List<ScmSupplierChangeItem> items)
    {
        ChangeVO vo = ChangeVO.from(change, items);
        return vo;
    }

    private record NormalizedItem(String fieldPath, String oldValue, String newValue, String changeCategory)
    {
    }

    private record PreparedChange(String changeType, String changeReason, List<NormalizedItem> items)
    {
    }
}
