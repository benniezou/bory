package com.bory.scm.supplier.management.service.impl;

import java.time.LocalDateTime;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.management.constants.ScmSupplierManagementConstants;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevel;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevelChange;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTag;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTagRel;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.LevelChangeQuery;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.LevelChangeRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.LevelQuery;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagAssignRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagCreateRequest;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagQuery;
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos.TagRelQuery;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementLevelChangeMapper;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementLevelMapper;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementTagMapper;
import com.bory.scm.supplier.management.mapper.ScmSupplierManagementTagRelMapper;
import com.bory.scm.supplier.management.service.IScmSupplierManagementService;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.LevelChangeVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.LevelVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.TagRelVO;
import com.bory.scm.supplier.management.vo.ScmSupplierManagementVOs.TagVO;

@Service
public class ScmSupplierManagementServiceImpl implements IScmSupplierManagementService
{
    private final ScmSupplierManagementLevelMapper levelMapper;
    private final ScmSupplierManagementTagMapper tagMapper;
    private final ScmSupplierManagementTagRelMapper tagRelMapper;
    private final ScmSupplierManagementLevelChangeMapper changeMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmNumberService numberService;

    public ScmSupplierManagementServiceImpl(ScmSupplierManagementLevelMapper levelMapper,
            ScmSupplierManagementTagMapper tagMapper, ScmSupplierManagementTagRelMapper tagRelMapper,
            ScmSupplierManagementLevelChangeMapper changeMapper, ScmSupplierMapper supplierMapper,
            ScmNumberService numberService)
    {
        this.levelMapper = levelMapper;
        this.tagMapper = tagMapper;
        this.tagRelMapper = tagRelMapper;
        this.changeMapper = changeMapper;
        this.supplierMapper = supplierMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<LevelVO> pageLevels(Page<ScmSupplierManagementLevel> page, LevelQuery query)
    {
        LambdaQueryWrapper<ScmSupplierManagementLevel> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierManagementLevel::getSupplierId, query.getSupplierId());
            }
            String level = ScmSupplierConstants.upperOrNull(query.getManagementLevelCode());
            if (level != null)
            {
                wrapper.eq(ScmSupplierManagementLevel::getManagementLevelCode,
                        ScmSupplierManagementConstants.requireLevel(level, "管理等级"));
            }
        }
        wrapper.orderByDesc(ScmSupplierManagementLevel::getUpdatedAt)
                .orderByDesc(ScmSupplierManagementLevel::getId);
        return levelMapper.selectPage(page, wrapper).convert(LevelVO::from);
    }

    @Override
    public LevelVO levelDetail(Long levelId)
    {
        ScmSupplierManagementLevel level = levelMapper.selectById(levelId);
        if (level == null)
        {
            throw new ServiceException("供应商管理等级不存在", HttpStatus.NOT_FOUND);
        }
        return LevelVO.from(level);
    }

    @Override
    public IPage<TagVO> pageTags(Page<ScmSupplierManagementTag> page, TagQuery query)
    {
        LambdaQueryWrapper<ScmSupplierManagementTag> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierManagementTag::getTagCode, keyword)
                        .or().like(ScmSupplierManagementTag::getTagName, keyword));
            }
            String category = ScmSupplierConstants.upperOrNull(query.getTagCategory());
            if (category != null)
            {
                wrapper.eq(ScmSupplierManagementTag::getTagCategory, category);
            }
            String status = ScmSupplierConstants.upperOrNull(query.getStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierManagementTag::getStatus,
                        ScmSupplierConstants.requireOneOf(status,
                                ScmSupplierManagementConstants.TAG_STATUSES, "标签状态"));
            }
        }
        wrapper.orderByAsc(ScmSupplierManagementTag::getSortOrder)
                .orderByAsc(ScmSupplierManagementTag::getId);
        return tagMapper.selectPage(page, wrapper).convert(TagVO::from);
    }

    @Override
    @Transactional
    public TagVO createTag(TagCreateRequest request, Long operatorId)
    {
        ScmSupplierManagementConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("标签请求不能为空");
        }
        String code = ScmSupplierConstants.upperOrNull(request.tagCode());
        String name = ScmSupplierConstants.trimToNull(request.tagName());
        String category = ScmSupplierConstants.upperOrNull(request.tagCategory());
        if (code == null || name == null || category == null)
        {
            throw new ServiceException("标签编码、名称和分类不能为空");
        }
        if (tagMapper.selectByTagCode(code) != null)
        {
            throw new ServiceException("供应商标签编码已存在：" + code, HttpStatus.CONFLICT);
        }
        ScmSupplierManagementTag tag = new ScmSupplierManagementTag();
        tag.setId(IdWorker.getId());
        tag.setTagCode(code);
        tag.setTagName(name);
        tag.setTagCategory(category);
        tag.setDescription(ScmSupplierConstants.trimToNull(request.description()));
        tag.setStatus(StringUtils.isBlank(request.status()) ? "ACTIVE"
                : ScmSupplierConstants.requireOneOf(request.status().trim().toUpperCase(),
                        ScmSupplierManagementConstants.TAG_STATUSES, "标签状态"));
        tag.setSortOrder(request.sortOrder() == null ? 1 : request.sortOrder());
        tag.setCreatedAt(LocalDateTime.now());
        try
        {
            tagMapper.insert(tag);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("供应商标签编码已存在：" + code, HttpStatus.CONFLICT);
        }
        return TagVO.from(tag);
    }

    @Override
    @Transactional
    public TagRelVO assignTag(TagAssignRequest request, Long operatorId)
    {
        ScmSupplierManagementConstants.requireOperator(operatorId);
        if (request == null || request.supplierId() == null || request.tagId() == null)
        {
            throw new ServiceException("供应商和标签不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierManagementTag tag = tagMapper.selectById(request.tagId());
        if (tag == null)
        {
            throw new ServiceException("供应商标签不存在", HttpStatus.NOT_FOUND);
        }
        if (!"ACTIVE".equals(tag.getStatus()))
        {
            throw new ServiceException("供应商标签未启用");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveAt = request.effectiveAt() == null ? now : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("标签失效时间必须晚于生效时间");
        }
        ScmSupplierManagementTagRel current = tagRelMapper
                .selectCurrentBySupplierAndTagForUpdate(request.supplierId(), request.tagId());
        if (current != null)
        {
            throw new ServiceException("该供应商已存在相同的有效标签");
        }
        String sourceType = StringUtils.isBlank(request.sourceType()) ? "MANUAL"
                : ScmSupplierConstants.requireOneOf(request.sourceType().trim().toUpperCase(),
                        ScmSupplierManagementConstants.TAG_SOURCE_TYPES, "标签来源类型");
        ScmSupplierManagementTagRel rel = new ScmSupplierManagementTagRel();
        rel.setId(IdWorker.getId());
        rel.setSupplierId(request.supplierId());
        rel.setTagId(request.tagId());
        rel.setEffectiveAt(effectiveAt);
        rel.setExpireAt(request.expireAt());
        rel.setIsCurrent(1);
        rel.setSourceType(sourceType);
        rel.setSourceId(request.sourceId());
        rel.setAssignedBy(operatorId);
        rel.setAssignedAt(now);
        rel.setRemark(ScmSupplierConstants.trimToNull(request.remark()));
        try
        {
            tagRelMapper.insert(rel);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("该供应商已存在相同的有效标签", HttpStatus.CONFLICT);
        }
        return TagRelVO.from(rel, tag);
    }

    @Override
    @Transactional
    public TagRelVO endTagRelation(Long relId, Long operatorId)
    {
        ScmSupplierManagementConstants.requireOperator(operatorId);
        ScmSupplierManagementTagRel rel = tagRelMapper.selectByIdForUpdate(relId);
        if (rel == null)
        {
            throw new ServiceException("供应商标签关系不存在", HttpStatus.NOT_FOUND);
        }
        if (rel.getIsCurrent() == null || rel.getIsCurrent() != 1)
        {
            throw new ServiceException("标签关系已失效");
        }
        rel.setIsCurrent(0);
        rel.setExpireAt(LocalDateTime.now());
        tagRelMapper.updateById(rel);
        return TagRelVO.from(rel, tagMapper.selectById(rel.getTagId()));
    }

    @Override
    public IPage<TagRelVO> pageTagRelations(Page<ScmSupplierManagementTagRel> page, TagRelQuery query)
    {
        LambdaQueryWrapper<ScmSupplierManagementTagRel> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierManagementTagRel::getSupplierId, query.getSupplierId());
            }
            if (query.getTagId() != null)
            {
                wrapper.eq(ScmSupplierManagementTagRel::getTagId, query.getTagId());
            }
            if (query.getIsCurrent() != null)
            {
                wrapper.eq(ScmSupplierManagementTagRel::getIsCurrent,
                        ScmSupplierConstants.requireFlag(query.getIsCurrent(), "当前标签标记",
                                ScmSupplierConstants.FLAG_NO));
            }
        }
        wrapper.orderByDesc(ScmSupplierManagementTagRel::getAssignedAt)
                .orderByDesc(ScmSupplierManagementTagRel::getId);
        return tagRelMapper.selectPage(page, wrapper)
                .convert(rel -> TagRelVO.from(rel, tagMapper.selectById(rel.getTagId())));
    }

    @Override
    public IPage<LevelChangeVO> pageLevelChanges(Page<ScmSupplierManagementLevelChange> page,
            LevelChangeQuery query)
    {
        LambdaQueryWrapper<ScmSupplierManagementLevelChange> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierManagementLevelChange::getSupplierId, query.getSupplierId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getChangeStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierManagementLevelChange::getChangeStatus,
                        ScmSupplierConstants.requireOneOf(status,
                                ScmSupplierManagementConstants.CHANGE_STATUSES, "等级变更状态"));
            }
            String proposed = ScmSupplierConstants.upperOrNull(query.getProposedLevelCode());
            if (proposed != null)
            {
                wrapper.eq(ScmSupplierManagementLevelChange::getProposedLevelCode,
                        ScmSupplierManagementConstants.requireLevel(proposed, "拟调整管理等级"));
            }
        }
        wrapper.orderByDesc(ScmSupplierManagementLevelChange::getCreatedAt)
                .orderByDesc(ScmSupplierManagementLevelChange::getId);
        return changeMapper.selectPage(page, wrapper).convert(LevelChangeVO::from);
    }

    @Override
    public LevelChangeVO levelChangeDetail(Long changeId)
    {
        ScmSupplierManagementLevelChange change = changeMapper.selectById(changeId);
        if (change == null)
        {
            throw new ServiceException("管理等级变更记录不存在", HttpStatus.NOT_FOUND);
        }
        return LevelChangeVO.from(change);
    }

    @Override
    @Transactional
    public LevelChangeVO createLevelChange(LevelChangeRequest request, Long operatorId)
    {
        ScmSupplierManagementConstants.requireOperator(operatorId);
        if (request == null || request.supplierId() == null)
        {
            throw new ServiceException("供应商不能为空");
        }
        String proposed = ScmSupplierManagementConstants.requireLevel(request.proposedLevelCode(),
                "管理等级");
        String recommended = StringUtils.isBlank(request.recommendedLevelCode()) ? null
                : ScmSupplierManagementConstants.requireLevel(request.recommendedLevelCode(),
                        "推荐管理等级");
        String reason = ScmSupplierConstants.trimToNull(request.changeReason());
        if (reason == null)
        {
            throw new ServiceException("管理等级变更原因不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(request.supplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierManagementLevel current = levelMapper.selectBySupplierIdForUpdate(
                request.supplierId());
        String previous = current != null && StringUtils.isNotBlank(current.getManagementLevelCode())
                ? current.getManagementLevelCode() : supplier.getManagementLevelCode();
        previous = ScmSupplierConstants.upperOrNull(previous);
        int approvalRequired = request.approvalRequired() != null
                ? ScmSupplierConstants.requireFlag(request.approvalRequired(), "是否需要审批",
                        ScmSupplierConstants.FLAG_NO)
                : (ScmSupplierManagementConstants.requiresApproval(previous, proposed)
                        ? ScmSupplierConstants.FLAG_YES : ScmSupplierConstants.FLAG_NO);
        LocalDateTime now = LocalDateTime.now();
        Long changeId = IdWorker.getId();
        ScmSupplierManagementLevelChange change = new ScmSupplierManagementLevelChange();
        change.setId(changeId);
        change.setChangeCode(numberService.next(
                ScmSupplierManagementConstants.NUMBER_RULE_LEVEL_CHANGE, changeId));
        change.setSupplierId(request.supplierId());
        change.setPreviousLevelCode(previous);
        change.setRecommendedLevelCode(recommended);
        change.setProposedLevelCode(proposed);
        change.setPerformanceAssessmentId(request.performanceAssessmentId());
        change.setRiskAssessmentId(request.riskAssessmentId());
        change.setChangeReason(reason);
        change.setApprovalRequired(approvalRequired);
        change.setApplicantId(operatorId);
        change.setCreatedAt(now);
        if (approvalRequired == ScmSupplierConstants.FLAG_YES)
        {
            change.setChangeStatus(ScmSupplierManagementConstants.CHANGE_PENDING);
        }
        else
        {
            change.setChangeStatus(ScmSupplierManagementConstants.CHANGE_EFFECTIVE);
            change.setEffectiveAt(now);
        }
        try
        {
            changeMapper.insert(change);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("管理等级变更编码重复", HttpStatus.CONFLICT);
        }
        if (approvalRequired == ScmSupplierConstants.FLAG_NO)
        {
            applyLevelChange(change, supplier, current, operatorId, now);
        }
        return LevelChangeVO.from(change);
    }

    @Override
    @Transactional
    public LevelChangeVO approveLevelChange(Long changeId, Long operatorId)
    {
        ScmSupplierManagementConstants.requireOperator(operatorId);
        ScmSupplierManagementLevelChange change = changeMapper.selectByIdForUpdate(changeId);
        if (change == null)
        {
            throw new ServiceException("管理等级变更记录不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierManagementConstants.CHANGE_PENDING.equals(change.getChangeStatus()))
        {
            throw new ServiceException("仅待审批的管理等级变更允许审批");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(change.getSupplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierManagementLevel current = levelMapper.selectBySupplierIdForUpdate(
                change.getSupplierId());
        LocalDateTime now = LocalDateTime.now();
        if (current != null && StringUtils.isNotBlank(current.getManagementLevelCode()))
        {
            change.setPreviousLevelCode(current.getManagementLevelCode());
        }
        change.setChangeStatus(ScmSupplierManagementConstants.CHANGE_EFFECTIVE);
        change.setReviewedBy(operatorId);
        change.setReviewedAt(now);
        change.setEffectiveAt(now);
        changeMapper.updateById(change);
        applyLevelChange(change, supplier, current, operatorId, now);
        return LevelChangeVO.from(change);
    }

    @Override
    @Transactional
    public LevelChangeVO rejectLevelChange(Long changeId, Long operatorId)
    {
        ScmSupplierManagementConstants.requireOperator(operatorId);
        ScmSupplierManagementLevelChange change = changeMapper.selectByIdForUpdate(changeId);
        if (change == null)
        {
            throw new ServiceException("管理等级变更记录不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierManagementConstants.CHANGE_PENDING.equals(change.getChangeStatus()))
        {
            throw new ServiceException("仅待审批的管理等级变更允许驳回");
        }
        change.setChangeStatus(ScmSupplierManagementConstants.CHANGE_REJECTED);
        change.setReviewedBy(operatorId);
        change.setReviewedAt(LocalDateTime.now());
        changeMapper.updateById(change);
        return LevelChangeVO.from(change);
    }

    private void applyLevelChange(ScmSupplierManagementLevelChange change, ScmSupplier supplier,
            ScmSupplierManagementLevel current, Long operatorId, LocalDateTime now)
    {
        if (current == null)
        {
            ScmSupplierManagementLevel created = new ScmSupplierManagementLevel();
            created.setId(IdWorker.getId());
            created.setSupplierId(change.getSupplierId());
            created.setManagementLevelCode(change.getProposedLevelCode());
            created.setRecommendedLevelCode(change.getRecommendedLevelCode());
            created.setRecommendationReason(change.getRecommendedLevelCode() == null ? null
                    : change.getChangeReason());
            created.setPreviousLevelCode(change.getPreviousLevelCode());
            created.setLevelChangeId(change.getId());
            created.setEffectiveAt(now);
            created.setUpdatedBy(operatorId);
            created.setUpdatedAt(now);
            levelMapper.insert(created);
        }
        else
        {
            current.setManagementLevelCode(change.getProposedLevelCode());
            current.setRecommendedLevelCode(change.getRecommendedLevelCode());
            current.setRecommendationReason(change.getRecommendedLevelCode() == null ? null
                    : change.getChangeReason());
            current.setPreviousLevelCode(change.getPreviousLevelCode());
            current.setLevelChangeId(change.getId());
            current.setEffectiveAt(now);
            current.setExpireAt(null);
            current.setUpdatedBy(operatorId);
            current.setUpdatedAt(now);
            levelMapper.updateById(current);
        }
        supplier.setManagementLevelCode(change.getProposedLevelCode());
        supplier.setManagementLevelChangeId(change.getId());
        supplier.setManagementLevelUpdatedAt(now);
        supplierMapper.updateById(supplier);
    }
}
