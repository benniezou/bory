package com.bory.scm.supplier.master.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.ADMISSION_APPROVED;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.ADMISSION_DRAFT;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.ADMISSION_STATUSES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_DIMENSIONS;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_STATUSES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_STATUS_ACTIVE;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.COOPERATION_ACTIVE;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.COOPERATION_NOT_STARTED;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.COOPERATION_STATUSES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.COOPERATION_SUSPENDED;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.COOPERATION_TERMINATED;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_NO;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_YES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.MANAGEMENT_LEVELS;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.MANAGEMENT_NORMAL;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.RISK_LEVELS;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.RISK_LOW;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.domain.ScmSupplierCategoryRel;
import com.bory.scm.supplier.master.domain.ScmSupplierProfileVersion;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryRelMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierProfileVersionMapper;
import com.bory.scm.supplier.master.service.IScmSupplierMasterService;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.master.support.SupplierRegistrationCipher;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.CategoryRelVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.CategoryVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.DetailVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.SupplierVO;

@Service
public class ScmSupplierMasterServiceImpl implements IScmSupplierMasterService
{
    private static final int SNAPSHOT_SCHEMA_VERSION = 1;
    private static final DateTimeFormatter SNAPSHOT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierProfileVersionMapper profileVersionMapper;
    private final ScmSupplierCategoryMapper categoryMapper;
    private final ScmSupplierCategoryRelMapper categoryRelMapper;
    private final ScmNumberService numberService;
    private final SupplierRegistrationCipher registrationCipher;

    public ScmSupplierMasterServiceImpl(ScmSupplierMapper supplierMapper,
            ScmSupplierProfileVersionMapper profileVersionMapper,
            ScmSupplierCategoryMapper categoryMapper,
            ScmSupplierCategoryRelMapper categoryRelMapper,
            ScmNumberService numberService,
            SupplierRegistrationCipher registrationCipher)
    {
        this.supplierMapper = supplierMapper;
        this.profileVersionMapper = profileVersionMapper;
        this.categoryMapper = categoryMapper;
        this.categoryRelMapper = categoryRelMapper;
        this.numberService = numberService;
        this.registrationCipher = registrationCipher;
    }

    @Override
    public IPage<SupplierVO> page(Page<ScmSupplier> page, ScmSupplierMasterDtos.Query query)
    {
        ScmSupplierMasterDtos.Query q = query == null ? new ScmSupplierMasterDtos.Query() : query;
        LambdaQueryWrapper<ScmSupplier> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplier::getSupplierCode, keyword)
                    .or().like(ScmSupplier::getSupplierName, keyword)
                    .or().like(ScmSupplier::getSupplierShortName, keyword));
        }
        String supplierCode = trimToNull(q.getSupplierCode());
        if (supplierCode != null)
        {
            wrapper.like(ScmSupplier::getSupplierCode, supplierCode);
        }
        String supplierName = trimToNull(q.getSupplierName());
        if (supplierName != null)
        {
            wrapper.like(ScmSupplier::getSupplierName, supplierName);
        }
        String admissionStatus = optionalOneOf(upperOrNull(q.getAdmissionStatus()),
                ADMISSION_STATUSES, "准入状态");
        if (admissionStatus != null)
        {
            wrapper.eq(ScmSupplier::getAdmissionStatus, admissionStatus);
        }
        String cooperationStatus = optionalOneOf(upperOrNull(q.getCooperationStatus()),
                COOPERATION_STATUSES, "合作状态");
        if (cooperationStatus != null)
        {
            wrapper.eq(ScmSupplier::getCooperationStatus, cooperationStatus);
        }
        String riskLevel = optionalOneOf(upperOrNull(q.getRiskLevel()),
                RISK_LEVELS, "风险等级");
        if (riskLevel != null)
        {
            wrapper.eq(ScmSupplier::getRiskLevel, riskLevel);
        }
        String managementLevel = optionalOneOf(upperOrNull(q.getManagementLevelCode()),
                MANAGEMENT_LEVELS, "管理等级");
        if (managementLevel != null)
        {
            wrapper.eq(ScmSupplier::getManagementLevelCode, managementLevel);
        }

        String categoryDimension = optionalOneOf(upperOrNull(q.getCategoryDimension()),
                CATEGORY_DIMENSIONS, "分类维度");
        Long categoryId = q.getCategoryId();
        if (categoryId != null || categoryDimension != null)
        {
            LambdaQueryWrapper<ScmSupplierCategoryRel> relQuery = new LambdaQueryWrapper<ScmSupplierCategoryRel>()
                    .select(ScmSupplierCategoryRel::getSupplierId)
                    .eq(ScmSupplierCategoryRel::getIsCurrent, FLAG_YES);
            if (categoryId != null)
            {
                relQuery.eq(ScmSupplierCategoryRel::getCategoryId, categoryId);
            }
            if (categoryDimension != null)
            {
                relQuery.eq(ScmSupplierCategoryRel::getCategoryDimension, categoryDimension);
            }
            List<Long> supplierIds = categoryRelMapper.selectList(relQuery).stream()
                    .map(ScmSupplierCategoryRel::getSupplierId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            if (supplierIds.isEmpty())
            {
                Page<SupplierVO> empty = new Page<>(page.getCurrent(), page.getSize(), 0);
                empty.setRecords(List.of());
                return empty;
            }
            wrapper.in(ScmSupplier::getId, supplierIds);
        }
        wrapper.orderByDesc(ScmSupplier::getCreatedAt);
        IPage<ScmSupplier> result = supplierMapper.selectPage(page, wrapper);
        Page<SupplierVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(SupplierVO::from).toList());
        return voPage;
    }

    @Override
    public DetailVO detail(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(id);
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return new DetailVO(SupplierVO.from(supplier), loadCurrentCategories(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SupplierVO create(ScmSupplierMasterDtos.SaveRequest request, Long operatorId)
    {
        return createWithAdmissionStatus(request, operatorId, ADMISSION_DRAFT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SupplierVO createApproved(ScmSupplierMasterDtos.SaveRequest request, Long operatorId)
    {
        return createWithAdmissionStatus(request, operatorId, ADMISSION_APPROVED);
    }

    private SupplierVO createWithAdmissionStatus(ScmSupplierMasterDtos.SaveRequest request, Long operatorId,
            String admissionStatus)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("供应商档案不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(IdWorker.getId());
        applyEditableFields(supplier, request, true);
        supplier.setAdmissionStatus(admissionStatus);
        supplier.setCooperationStatus(COOPERATION_NOT_STARTED);
        supplier.setRiskLevel(RISK_LOW);
        supplier.setManagementLevelCode(MANAGEMENT_NORMAL);
        supplier.setSupplierStatus(deriveSupplierStatus(admissionStatus, COOPERATION_NOT_STARTED));
        supplier.setProfileVersion(1);
        Long versionId = IdWorker.getId();
        supplier.setCurrentProfileVersionId(versionId);
        supplier.setCreatedBy(operatorId);
        supplier.setCreatedAt(now);
        supplier.setUpdatedBy(operatorId);
        supplier.setUpdatedAt(now);
        supplier.setDeleted(0);
        supplier.setSupplierCode(numberService.next("SCM_SUPPLIER", supplier.getId()));
        checkRegistrationUnique(supplier, null);
        try
        {
            supplierMapper.insert(supplier);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("供应商编码或注册编号已存在，请刷新后重试", HttpStatus.CONFLICT);
        }
        String changeReason = trimToNull(request.changeReason());
        List<CategoryRelVO> categories = request.categories() == null ? List.of()
                : replaceCategories(supplier.getId(), request.categories(), operatorId, now);
        recordProfileVersion(supplier, categories, 1, changeReason == null ? "初始建档" : changeReason,
                operatorId, now, versionId, null);
        return SupplierVO.from(supplier);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SupplierVO update(Long id, ScmSupplierMasterDtos.SaveRequest request, Long operatorId)
    {
        return updateWithChange(id, request, operatorId, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SupplierVO applyChange(Long id, ScmSupplierMasterDtos.SaveRequest request, Long changeId,
            Long operatorId)
    {
        if (changeId == null)
        {
            throw new ServiceException("变更申请ID不能为空");
        }
        return updateWithChange(id, request, operatorId, changeId);
    }

    private SupplierVO updateWithChange(Long id, ScmSupplierMasterDtos.SaveRequest request, Long operatorId,
            Long changeId)
    {
        requireOperator(operatorId);
        if (id == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("供应商档案不能为空");
        }
        ScmSupplier existing = supplierMapper.selectByIdForUpdate(id);
        if (existing == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        OptimisticLockUtils.requireVersion(request.profileVersion(), "供应商档案");
        if (!Objects.equals(existing.getProfileVersion(), request.profileVersion()))
        {
            throw new ServiceException("供应商档案已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now();
        applyEditableFields(existing, request, false);
        List<CategoryRelVO> categories = request.categories() == null ? loadCurrentCategories(id)
                : replaceCategories(id, request.categories(), operatorId, now);
        int baseVersion = existing.getProfileVersion() == null ? 1 : existing.getProfileVersion();
        int nextVersion = baseVersion + 1;
        Long versionId = IdWorker.getId();
        existing.setProfileVersion(nextVersion);
        existing.setCurrentProfileVersionId(versionId);
        existing.setSupplierStatus(deriveSupplierStatus(existing.getAdmissionStatus(),
                existing.getCooperationStatus()));
        existing.setUpdatedBy(operatorId);
        existing.setUpdatedAt(now);
        checkRegistrationUnique(existing, id);
        String changeReason = trimToNull(request.changeReason());
        recordProfileVersion(existing, categories, nextVersion, changeReason, operatorId, now, versionId,
                changeId);
        try
        {
            int rows = supplierMapper.updateById(existing);
            OptimisticLockUtils.checkUpdated(rows, "供应商档案");
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该注册编号已存在对应供应商，请刷新后重试", HttpStatus.CONFLICT);
        }
        return SupplierVO.from(existing);
    }

    @Override
    public List<CategoryVO> listCategories(String dimension, String status)
    {
        String dim = optionalOneOf(upperOrNull(dimension), CATEGORY_DIMENSIONS, "分类维度");
        String st = optionalOneOf(upperOrNull(status), CATEGORY_STATUSES, "分类状态");
        List<ScmSupplierCategory> rows = categoryMapper.selectList(new LambdaQueryWrapper<ScmSupplierCategory>()
                .eq(dim != null, ScmSupplierCategory::getCategoryDimension, dim)
                .eq(st != null, ScmSupplierCategory::getStatus, st)
                .orderByAsc(ScmSupplierCategory::getCategoryDimension)
                .orderByAsc(ScmSupplierCategory::getSortOrder)
                .orderByAsc(ScmSupplierCategory::getId));
        return rows.stream().map(CategoryVO::from).toList();
    }

    private void applyEditableFields(ScmSupplier target, ScmSupplierMasterDtos.SaveRequest request, boolean create)
    {
        target.setSupplierName(requireName(request.supplierName(), "供应商名称"));
        target.setSupplierNameEn(trimToNull(request.supplierNameEn()));
        target.setSupplierShortName(trimToNull(request.supplierShortName()));
        target.setLegalRepresentative(trimToNull(request.legalRepresentative()));
        target.setRegisteredAddress(trimToNull(request.registeredAddress()));
        target.setBusinessAddress(trimToNull(request.businessAddress()));
        target.setEstablishmentDate(request.establishmentDate());
        if (request.registeredCapital() != null && request.registeredCapital().signum() < 0)
        {
            throw new ServiceException("注册资本不能为负数");
        }
        target.setRegisteredCapital(request.registeredCapital());
        String currency = upperOrNull(request.registeredCapitalCurrency());
        if (currency != null && currency.length() != 3)
        {
            throw new ServiceException("注册资本币种必须为3位字母代码");
        }
        target.setRegisteredCapitalCurrency(currency);
        target.setBusinessScope(trimToNull(request.businessScope()));
        target.setRemark(trimToNull(request.remark()));
        applyRegistrationFields(target, request, create);
    }

    private void applyRegistrationFields(ScmSupplier target, ScmSupplierMasterDtos.SaveRequest request, boolean create)
    {
        String country = upperOrNull(request.registrationCountryCode());
        if (country != null && country.length() != 2)
        {
            throw new ServiceException("注册国家/地区代码必须为2位");
        }
        String registrationType = upperOrNull(request.registrationType());
        String registrationNo = request.registrationNo();
        if (create)
        {
            String normalizedNo = trimToNull(registrationNo);
            if (normalizedNo == null)
            {
                if (country != null || registrationType != null)
                {
                    throw new ServiceException("填写注册国家/地区或证件类型时必须同时填写注册编号");
                }
                target.setRegistrationCountryCode(null);
                target.setRegistrationType(null);
                target.setRegistrationNoEncrypted(null);
                target.setRegistrationNoHash(null);
                return;
            }
            requireRegistrationIdentity(country, registrationType);
            target.setRegistrationCountryCode(country);
            target.setRegistrationType(registrationType);
            target.setRegistrationNoEncrypted(registrationCipher.encrypt(normalizedNo));
            target.setRegistrationNoHash(registrationCipher.hash(normalizedNo));
            return;
        }
        if (registrationNo != null)
        {
            String normalizedNo = trimToNull(registrationNo);
            if (normalizedNo == null)
            {
                target.setRegistrationCountryCode(null);
                target.setRegistrationType(null);
                target.setRegistrationNoEncrypted(null);
                target.setRegistrationNoHash(null);
                return;
            }
            requireRegistrationIdentity(country, registrationType);
            target.setRegistrationCountryCode(country);
            target.setRegistrationType(registrationType);
            target.setRegistrationNoEncrypted(registrationCipher.encrypt(normalizedNo));
            target.setRegistrationNoHash(registrationCipher.hash(normalizedNo));
            return;
        }
        if (country == null && registrationType == null)
        {
            return;
        }
        if (country == null || registrationType == null)
        {
            throw new ServiceException("修改注册国家/地区或证件类型时必须同时提供两者");
        }
        if (target.getRegistrationNoHash() == null)
        {
            throw new ServiceException("填写注册国家/地区或证件类型时必须同时填写注册编号");
        }
        target.setRegistrationCountryCode(country);
        target.setRegistrationType(registrationType);
    }

    private void requireRegistrationIdentity(String country, String registrationType)
    {
        if (country == null || registrationType == null)
        {
            throw new ServiceException("填写注册编号时必须同时填写注册国家/地区和注册证件类型");
        }
    }

    private void checkRegistrationUnique(ScmSupplier supplier, Long excludeId)
    {
        String hash = supplier.getRegistrationNoHash();
        String country = supplier.getRegistrationCountryCode();
        String registrationType = supplier.getRegistrationType();
        if (hash == null || country == null || registrationType == null)
        {
            return;
        }
        Long count = supplierMapper.selectCount(new LambdaQueryWrapper<ScmSupplier>()
                .eq(ScmSupplier::getRegistrationNoHash, hash)
                .eq(ScmSupplier::getRegistrationCountryCode, country)
                .eq(ScmSupplier::getRegistrationType, registrationType)
                .ne(excludeId != null, ScmSupplier::getId, excludeId));
        if (count != null && count > 0)
        {
            throw new ServiceException("该注册编号已存在对应供应商，请勿重复建档");
        }
    }

    private List<CategoryRelVO> replaceCategories(Long supplierId, List<ScmSupplierMasterDtos.CategorySelection> selections,
            Long operatorId, LocalDateTime now)
    {
        List<ScmSupplierMasterDtos.CategorySelection> input = selections == null ? List.of() : selections;
        Set<Long> seen = new HashSet<>();
        List<Long> ids = new ArrayList<>();
        Map<Long, Integer> primaryFlags = new HashMap<>();
        for (ScmSupplierMasterDtos.CategorySelection selection : input)
        {
            if (selection == null || selection.categoryId() == null)
            {
                throw new ServiceException("分类ID不能为空");
            }
            if (!seen.add(selection.categoryId()))
            {
                throw new ServiceException("同一分类不能重复选择");
            }
            int flag = requireFlag(selection.isPrimary(), "主要分类标记", FLAG_NO);
            primaryFlags.put(selection.categoryId(), flag);
            ids.add(selection.categoryId());
        }
        Map<Long, ScmSupplierCategory> categoryMap = loadCategories(ids);
        List<CategoryDraft> drafts = new ArrayList<>();
        Map<String, List<CategoryDraft>> byDimension = new LinkedHashMap<>();
        for (Long categoryId : ids)
        {
            ScmSupplierCategory category = categoryMap.get(categoryId);
            if (category == null)
            {
                throw new ServiceException("供应商分类不存在：" + categoryId);
            }
            if (!CATEGORY_STATUS_ACTIVE.equals(category.getStatus()))
            {
                throw new ServiceException("供应商分类已停用：" + category.getCategoryName());
            }
            String dimension = requireOneOf(category.getCategoryDimension(), CATEGORY_DIMENSIONS, "分类维度");
            CategoryDraft draft = new CategoryDraft(category, dimension, primaryFlags.get(categoryId));
            drafts.add(draft);
            byDimension.computeIfAbsent(dimension, k -> new ArrayList<>()).add(draft);
        }
        for (Map.Entry<String, List<CategoryDraft>> entry : byDimension.entrySet())
        {
            List<CategoryDraft> group = entry.getValue();
            long primaryCount = group.stream().filter(d -> d.isPrimary == FLAG_YES).count();
            if (primaryCount > 1)
            {
                throw new ServiceException("同一分类维度只能指定一个主要分类：" + entry.getKey());
            }
            if (primaryCount == 0)
            {
                group.get(0).isPrimary = FLAG_YES;
            }
        }
        try
        {
            categoryRelMapper.expireCurrent(supplierId, now);
            List<CategoryRelVO> result = new ArrayList<>();
            for (CategoryDraft draft : drafts)
            {
                ScmSupplierCategoryRel rel = new ScmSupplierCategoryRel();
                rel.setId(IdWorker.getId());
                rel.setSupplierId(supplierId);
                rel.setCategoryId(draft.category.getId());
                rel.setCategoryDimension(draft.dimension);
                rel.setIsPrimary(draft.isPrimary);
                rel.setIsCurrent(FLAG_YES);
                rel.setEffectiveAt(now);
                rel.setExpireAt(null);
                rel.setCreatedBy(operatorId);
                rel.setCreatedAt(now);
                categoryRelMapper.insert(rel);
                result.add(new CategoryRelVO(rel.getId(), draft.category.getId(), draft.category.getCategoryCode(),
                        draft.category.getCategoryName(), draft.dimension, draft.isPrimary, now));
            }
            result.sort(Comparator.comparing(CategoryRelVO::categoryDimension)
                    .thenComparing(CategoryRelVO::categoryId));
            return result;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("供应商分类关系冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
    }

    private List<CategoryRelVO> loadCurrentCategories(Long supplierId)
    {
        List<ScmSupplierCategoryRel> relations = categoryRelMapper.selectList(new LambdaQueryWrapper<ScmSupplierCategoryRel>()
                .eq(ScmSupplierCategoryRel::getSupplierId, supplierId)
                .eq(ScmSupplierCategoryRel::getIsCurrent, FLAG_YES)
                .orderByAsc(ScmSupplierCategoryRel::getCategoryDimension)
                .orderByDesc(ScmSupplierCategoryRel::getIsPrimary)
                .orderByAsc(ScmSupplierCategoryRel::getCategoryId));
        if (relations == null || relations.isEmpty())
        {
            return List.of();
        }
        List<Long> categoryIds = relations.stream()
                .map(ScmSupplierCategoryRel::getCategoryId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, ScmSupplierCategory> categoryMap = loadCategories(categoryIds);
        return relations.stream().map(rel -> {
            ScmSupplierCategory category = categoryMap.get(rel.getCategoryId());
            return new CategoryRelVO(rel.getId(), rel.getCategoryId(),
                    category == null ? null : category.getCategoryCode(),
                    category == null ? null : category.getCategoryName(),
                    rel.getCategoryDimension(), rel.getIsPrimary(), rel.getEffectiveAt());
        }).toList();
    }

    private Map<Long, ScmSupplierCategory> loadCategories(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Map.of();
        }
        List<ScmSupplierCategory> rows = categoryMapper.selectBatchIds(ids);
        if (rows == null || rows.isEmpty())
        {
            return Map.of();
        }
        return rows.stream().collect(Collectors.toMap(ScmSupplierCategory::getId, Function.identity()));
    }

    private void recordProfileVersion(ScmSupplier supplier, List<CategoryRelVO> categories, int versionNo,
            String changeReason, Long operatorId, LocalDateTime now, Long versionId, Long changeId)
    {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("snapshotSchemaVersion", SNAPSHOT_SCHEMA_VERSION);
        Map<String, Object> supplierMap = new LinkedHashMap<>();
        supplierMap.put("id", supplier.getId());
        supplierMap.put("supplierCode", supplier.getSupplierCode());
        supplierMap.put("supplierName", supplier.getSupplierName());
        supplierMap.put("supplierNameEn", supplier.getSupplierNameEn());
        supplierMap.put("supplierShortName", supplier.getSupplierShortName());
        supplierMap.put("registrationCountryCode", supplier.getRegistrationCountryCode());
        supplierMap.put("registrationType", supplier.getRegistrationType());
        supplierMap.put("hasRegistrationNo", supplier.getRegistrationNoHash() != null);
        supplierMap.put("legalRepresentative", supplier.getLegalRepresentative());
        supplierMap.put("registeredAddress", supplier.getRegisteredAddress());
        supplierMap.put("businessAddress", supplier.getBusinessAddress());
        supplierMap.put("establishmentDate", supplier.getEstablishmentDate() == null ? null
                : supplier.getEstablishmentDate().toString());
        supplierMap.put("registeredCapital", supplier.getRegisteredCapital());
        supplierMap.put("registeredCapitalCurrency", supplier.getRegisteredCapitalCurrency());
        supplierMap.put("businessScope", supplier.getBusinessScope());
        supplierMap.put("admissionStatus", supplier.getAdmissionStatus());
        supplierMap.put("cooperationStatus", supplier.getCooperationStatus());
        supplierMap.put("riskLevel", supplier.getRiskLevel());
        supplierMap.put("managementLevelCode", supplier.getManagementLevelCode());
        supplierMap.put("managementLevelChangeId", supplier.getManagementLevelChangeId());
        supplierMap.put("managementLevelUpdatedAt", formatTime(supplier.getManagementLevelUpdatedAt()));
        supplierMap.put("currentProfileVersionId", versionId);
        supplierMap.put("profileVersion", versionNo);
        supplierMap.put("supplierStatus", supplier.getSupplierStatus());
        supplierMap.put("remark", supplier.getRemark());
        supplierMap.put("createdBy", supplier.getCreatedBy());
        supplierMap.put("createdAt", formatTime(supplier.getCreatedAt()));
        supplierMap.put("updatedBy", supplier.getUpdatedBy());
        supplierMap.put("updatedAt", formatTime(supplier.getUpdatedAt()));
        root.put("supplier", supplierMap);
        List<Map<String, Object>> categoryList = new ArrayList<>();
        if (categories != null)
        {
            for (CategoryRelVO category : categories)
            {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("categoryId", category.categoryId());
                item.put("categoryCode", category.categoryCode());
                item.put("categoryName", category.categoryName());
                item.put("categoryDimension", category.categoryDimension());
                item.put("isPrimary", category.isPrimary());
                item.put("effectiveAt", formatTime(category.effectiveAt()));
                categoryList.add(item);
            }
        }
        root.put("categories", categoryList);
        ScmSnapshotSupport.Snapshot snapshot = ScmSnapshotSupport.build(root);
        ScmSupplierProfileVersion version = new ScmSupplierProfileVersion();
        version.setId(versionId);
        version.setSupplierId(supplier.getId());
        version.setVersionNo(versionNo);
        version.setChangeId(changeId);
        version.setSnapshotSchemaVersion(SNAPSHOT_SCHEMA_VERSION);
        version.setProfileSnapshot(snapshot.json());
        version.setSnapshotDigest(snapshot.digest());
        version.setChangeReason(changeReason);
        version.setEffectiveAt(now);
        version.setCreatedBy(operatorId);
        version.setCreatedAt(now);
        profileVersionMapper.insert(version);
    }

    private static String deriveSupplierStatus(String admissionStatus, String cooperationStatus)
    {
        if (COOPERATION_ACTIVE.equals(cooperationStatus))
        {
            return COOPERATION_ACTIVE;
        }
        if (COOPERATION_SUSPENDED.equals(cooperationStatus))
        {
            return COOPERATION_SUSPENDED;
        }
        if (COOPERATION_TERMINATED.equals(cooperationStatus))
        {
            return COOPERATION_TERMINATED;
        }
        return trimToNull(admissionStatus) == null ? ADMISSION_DRAFT : admissionStatus;
    }

    private static String requireName(String value, String label)
    {
        String trimmed = trimToNull(value);
        if (trimmed == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        return trimmed;
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private static String formatTime(LocalDateTime time)
    {
        return time == null ? null : time.format(SNAPSHOT_TIME_FORMAT);
    }

    private static final class CategoryDraft
    {
        private final ScmSupplierCategory category;
        private final String dimension;
        private int isPrimary;

        private CategoryDraft(ScmSupplierCategory category, String dimension, int isPrimary)
        {
            this.category = category;
            this.dimension = dimension;
            this.isPrimary = isPrimary;
        }
    }
}
