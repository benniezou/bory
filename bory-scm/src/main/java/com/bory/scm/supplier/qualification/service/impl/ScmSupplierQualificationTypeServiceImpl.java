package com.bory.scm.supplier.qualification.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.EXPIRY_ACTIONS;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.EXPIRY_ACTION_WARNING_ONLY;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.OWNER_TYPES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.QUALIFICATION_CATEGORIES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.TYPE_STATUSES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.TYPE_STATUS_ACTIVE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.TYPE_STATUS_INACTIVE;

import java.time.LocalDateTime;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationTypeMapper;
import com.bory.scm.supplier.qualification.service.IScmSupplierQualificationTypeService;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.TypeVO;

@Service
public class ScmSupplierQualificationTypeServiceImpl implements IScmSupplierQualificationTypeService
{
    private final ScmSupplierQualificationTypeMapper typeMapper;

    public ScmSupplierQualificationTypeServiceImpl(ScmSupplierQualificationTypeMapper typeMapper)
    {
        this.typeMapper = typeMapper;
    }

    @Override
    public IPage<TypeVO> page(Page<ScmSupplierQualificationType> page, ScmSupplierQualificationDtos.TypeQuery query)
    {
        ScmSupplierQualificationDtos.TypeQuery q = query == null
                ? new ScmSupplierQualificationDtos.TypeQuery() : query;
        LambdaQueryWrapper<ScmSupplierQualificationType> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierQualificationType::getQualificationTypeCode, keyword)
                    .or().like(ScmSupplierQualificationType::getQualificationTypeName, keyword));
        }
        String status = optionalOneOf(upperOrNull(q.getStatus()), TYPE_STATUSES, "资质类型状态");
        if (status != null)
        {
            wrapper.eq(ScmSupplierQualificationType::getStatus, status);
        }
        String ownerType = optionalOneOf(upperOrNull(q.getOwnerType()), OWNER_TYPES, "资质归属主体类型");
        if (ownerType != null)
        {
            wrapper.eq(ScmSupplierQualificationType::getOwnerType, ownerType);
        }
        String category = optionalOneOf(upperOrNull(q.getQualificationCategory()), QUALIFICATION_CATEGORIES,
                "资质分类");
        if (category != null)
        {
            wrapper.eq(ScmSupplierQualificationType::getQualificationCategory, category);
        }
        wrapper.orderByAsc(ScmSupplierQualificationType::getSortOrder)
                .orderByAsc(ScmSupplierQualificationType::getId);
        IPage<ScmSupplierQualificationType> result = typeMapper.selectPage(page, wrapper);
        Page<TypeVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(TypeVO::from).toList());
        return voPage;
    }

    @Override
    public TypeVO detail(Long typeId)
    {
        if (typeId == null)
        {
            throw new ServiceException("资质类型ID不能为空");
        }
        ScmSupplierQualificationType type = typeMapper.selectById(typeId);
        if (type == null)
        {
            throw new ServiceException("资质类型不存在", HttpStatus.NOT_FOUND);
        }
        return TypeVO.from(type);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TypeVO create(ScmSupplierQualificationDtos.TypeSaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("资质类型不能为空");
        }
        NormalizedType normalized = validate(request);
        if (typeMapper.selectByCode(normalized.code) != null)
        {
            throw new ServiceException("资质类型编码已存在", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierQualificationType type = new ScmSupplierQualificationType();
        type.setId(IdWorker.getId());
        type.setQualificationTypeCode(normalized.code);
        type.setQualificationTypeName(normalized.name);
        type.setQualificationCategory(normalized.category);
        type.setOwnerType(normalized.ownerType);
        type.setDescription(normalized.description);
        type.setRequiredReview(normalized.requiredReview);
        type.setExpiryRequired(normalized.expiryRequired);
        type.setDefaultWarningDays(normalized.warningDays);
        type.setDefaultExpiryAction(normalized.expiryAction);
        type.setStatus(TYPE_STATUS_ACTIVE);
        type.setSortOrder(normalized.sortOrder);
        type.setCreatedAt(now);
        type.setUpdatedAt(now);
        try
        {
            typeMapper.insert(type);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质类型编码已存在", HttpStatus.CONFLICT);
        }
        return TypeVO.from(type);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TypeVO update(Long typeId, ScmSupplierQualificationDtos.TypeSaveRequest request)
    {
        if (typeId == null)
        {
            throw new ServiceException("资质类型ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("资质类型不能为空");
        }
        ScmSupplierQualificationType existing = typeMapper.selectByIdForUpdate(typeId);
        if (existing == null)
        {
            throw new ServiceException("资质类型不存在", HttpStatus.NOT_FOUND);
        }
        NormalizedType normalized = validate(request);
        if (!Objects.equals(normalized.code, existing.getQualificationTypeCode()))
        {
            throw new ServiceException("资质类型编码不允许修改");
        }
        if (!Objects.equals(normalized.ownerType, existing.getOwnerType()))
        {
            throw new ServiceException("资质归属主体类型不允许修改");
        }
        ScmSupplierQualificationType other = typeMapper.selectByCode(normalized.code);
        if (other != null && !Objects.equals(other.getId(), existing.getId()))
        {
            throw new ServiceException("资质类型编码已存在", HttpStatus.CONFLICT);
        }
        existing.setQualificationTypeName(normalized.name);
        existing.setQualificationCategory(normalized.category);
        existing.setDescription(normalized.description);
        existing.setRequiredReview(normalized.requiredReview);
        existing.setExpiryRequired(normalized.expiryRequired);
        existing.setDefaultWarningDays(normalized.warningDays);
        existing.setDefaultExpiryAction(normalized.expiryAction);
        existing.setSortOrder(normalized.sortOrder);
        existing.setUpdatedAt(LocalDateTime.now());
        try
        {
            typeMapper.updateById(existing);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质类型编码已存在", HttpStatus.CONFLICT);
        }
        return TypeVO.from(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TypeVO enable(Long typeId)
    {
        ScmSupplierQualificationType type = lock(typeId);
        if (TYPE_STATUS_ACTIVE.equals(type.getStatus()))
        {
            throw new ServiceException("已启用的资质类型不能重复启用");
        }
        type.setStatus(TYPE_STATUS_ACTIVE);
        type.setUpdatedAt(LocalDateTime.now());
        typeMapper.updateById(type);
        return TypeVO.from(type);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TypeVO disable(Long typeId)
    {
        ScmSupplierQualificationType type = lock(typeId);
        if (TYPE_STATUS_INACTIVE.equals(type.getStatus()))
        {
            throw new ServiceException("已停用的资质类型不能重复停用");
        }
        type.setStatus(TYPE_STATUS_INACTIVE);
        type.setUpdatedAt(LocalDateTime.now());
        typeMapper.updateById(type);
        return TypeVO.from(type);
    }

    private ScmSupplierQualificationType lock(Long typeId)
    {
        if (typeId == null)
        {
            throw new ServiceException("资质类型ID不能为空");
        }
        ScmSupplierQualificationType type = typeMapper.selectByIdForUpdate(typeId);
        if (type == null)
        {
            throw new ServiceException("资质类型不存在", HttpStatus.NOT_FOUND);
        }
        return type;
    }

    private NormalizedType validate(ScmSupplierQualificationDtos.TypeSaveRequest request)
    {
        String code = upperOrNull(request.qualificationTypeCode());
        if (code == null)
        {
            throw new ServiceException("资质类型编码不能为空");
        }
        String name = trimToNull(request.qualificationTypeName());
        if (name == null)
        {
            throw new ServiceException("资质类型名称不能为空");
        }
        String category = requireOneOf(upperOrNull(request.qualificationCategory()), QUALIFICATION_CATEGORIES,
                "资质分类");
        String ownerType = requireOneOf(upperOrNull(request.ownerType()), OWNER_TYPES, "资质归属主体类型");
        int requiredReview = requireFlag(request.requiredReview(), "是否必须审核", 1);
        int expiryRequired = requireFlag(request.expiryRequired(), "是否必填有效期", 0);
        int warningDays = request.defaultWarningDays() == null ? 30 : request.defaultWarningDays();
        if (warningDays < 0)
        {
            throw new ServiceException("默认预警天数不能小于0");
        }
        String expiryAction = upperOrNull(request.defaultExpiryAction());
        if (expiryAction == null)
        {
            expiryAction = EXPIRY_ACTION_WARNING_ONLY;
        }
        requireOneOf(expiryAction, EXPIRY_ACTIONS, "默认到期动作");
        int sortOrder = request.sortOrder() == null ? 0 : request.sortOrder();
        if (sortOrder < 0)
        {
            throw new ServiceException("排序号不能小于0");
        }
        return new NormalizedType(code, name, category, ownerType, trimToNull(request.description()),
                requiredReview, expiryRequired, warningDays, expiryAction, sortOrder);
    }

    private record NormalizedType(String code, String name, String category, String ownerType,
            String description, int requiredReview, int expiryRequired, int warningDays,
            String expiryAction, int sortOrder)
    {
    }
}
