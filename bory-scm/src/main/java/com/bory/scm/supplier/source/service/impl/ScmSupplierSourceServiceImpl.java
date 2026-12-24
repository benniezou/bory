package com.bory.scm.supplier.source.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_ACTIVE;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_PENDING;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_TERMINATED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.SOURCE_CREATE_COOPERATION_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.SOURCE_TYPES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_UNVERIFIED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_VERIFIED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.canTransitionCooperation;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.canTransitionVerification;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.master.support.SupplierRegistrationCipher;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceVersion;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceVersionMapper;
import com.bory.scm.supplier.source.service.IScmSupplierSourceService;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SourceVO;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SourceVersionVO;

@Service
public class ScmSupplierSourceServiceImpl implements IScmSupplierSourceService
{
    private static final int SNAPSHOT_SCHEMA_VERSION = 1;
    private static final DateTimeFormatter SNAPSHOT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ScmSupplierSourceMapper sourceMapper;
    private final ScmSupplierSourceVersionMapper versionMapper;
    private final ScmNumberService numberService;
    private final SupplierRegistrationCipher registrationCipher;

    public ScmSupplierSourceServiceImpl(ScmSupplierSourceMapper sourceMapper,
            ScmSupplierSourceVersionMapper versionMapper,
            ScmNumberService numberService,
            SupplierRegistrationCipher registrationCipher)
    {
        this.sourceMapper = sourceMapper;
        this.versionMapper = versionMapper;
        this.numberService = numberService;
        this.registrationCipher = registrationCipher;
    }

    @Override
    public IPage<SourceVO> page(Page<ScmSupplierSource> page, ScmSupplierSourceDtos.Query query)
    {
        ScmSupplierSourceDtos.Query q = query == null ? new ScmSupplierSourceDtos.Query() : query;
        String sourceType = optionalOneOf(upperOrNull(q.getSourceType()), SOURCE_TYPES, "生产来源类型");
        String verificationStatus = optionalOneOf(upperOrNull(q.getVerificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        String cooperationStatus = optionalOneOf(upperOrNull(q.getCooperationStatus()),
                COOPERATION_STATUSES, "合作状态");
        LambdaQueryWrapper<ScmSupplierSource> wrapper = new LambdaQueryWrapper<>();
        if (sourceType != null)
        {
            wrapper.eq(ScmSupplierSource::getSourceType, sourceType);
        }
        if (verificationStatus != null)
        {
            wrapper.eq(ScmSupplierSource::getVerificationStatus, verificationStatus);
        }
        if (cooperationStatus != null)
        {
            wrapper.eq(ScmSupplierSource::getCooperationStatus, cooperationStatus);
        }
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierSource::getSourceCode, keyword)
                    .or().like(ScmSupplierSource::getSourceName, keyword));
        }
        wrapper.orderByDesc(ScmSupplierSource::getCreatedAt)
                .orderByDesc(ScmSupplierSource::getId);
        IPage<ScmSupplierSource> result = sourceMapper.selectPage(page, wrapper);
        Page<SourceVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<ScmSupplierSource> records = result.getRecords() == null ? List.of() : result.getRecords();
        voPage.setRecords(records.stream().map(SourceVO::from).toList());
        return voPage;
    }

    @Override
    public SourceVO detail(Long sourceId)
    {
        return SourceVO.from(requireSource(sourceId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SourceVO create(ScmSupplierSourceDtos.SaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("生产来源主体信息不能为空");
        }
        String name = trimToNull(request.sourceName());
        if (name == null)
        {
            throw new ServiceException("生产来源主体名称不能为空");
        }
        String sourceType = optionalOneOf(upperOrNull(request.sourceType()), SOURCE_TYPES, "生产来源类型");
        if (sourceType == null)
        {
            throw new ServiceException("生产来源类型取值不合法：null");
        }
        String verificationStatus = optionalOneOf(upperOrNull(request.verificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        if (verificationStatus == null)
        {
            verificationStatus = VERIFICATION_UNVERIFIED;
        }
        String cooperationStatus = optionalOneOf(upperOrNull(request.cooperationStatus()),
                COOPERATION_STATUSES, "合作状态");
        if (cooperationStatus == null)
        {
            cooperationStatus = COOPERATION_PENDING;
        }
        if (!SOURCE_CREATE_COOPERATION_STATUSES.contains(cooperationStatus))
        {
            throw new ServiceException("新建生产来源主体合作状态只能是待合作或生效");
        }
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierSource source = new ScmSupplierSource();
        source.setId(IdWorker.getId());
        source.setSourceName(name);
        source.setSourceType(sourceType);
        source.setLegalRepresentative(trimToNull(request.legalRepresentative()));
        source.setRegisteredAddress(trimToNull(request.registeredAddress()));
        applyCreateRegistration(source, request);
        source.setVerificationStatus(verificationStatus);
        source.setCooperationStatus(cooperationStatus);
        source.setVersion(1);
        Long versionId = IdWorker.getId();
        source.setCurrentVersionId(versionId);
        source.setCreatedAt(now);
        source.setUpdatedAt(now);
        if (COOPERATION_ACTIVE.equals(cooperationStatus))
        {
            validateActivation(source);
        }
        source.setSourceCode(numberService.next("SCM_SUPPLIER_SOURCE", source.getId()));
        try
        {
            sourceMapper.insert(source);
            String changeReason = trimToNull(request.changeReason());
            recordSourceVersion(source, 1,
                    changeReason == null ? "新增生产来源主体" : changeReason, now, versionId);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("生产来源主体编码或注册编号冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return SourceVO.from(source);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SourceVO update(Long sourceId, ScmSupplierSourceDtos.SaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (sourceId == null)
        {
            throw new ServiceException("生产来源主体ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("生产来源主体信息不能为空");
        }
        ScmSupplierSource existing = sourceMapper.selectByIdForUpdate(sourceId);
        if (existing == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        if (COOPERATION_TERMINATED.equals(existing.getCooperationStatus()))
        {
            throw new ServiceException("已终止的生产来源主体不允许修改", HttpStatus.CONFLICT);
        }
        OptimisticLockUtils.requireVersion(request.version(), "生产来源主体");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("生产来源主体已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
        String requestedVerification = optionalOneOf(upperOrNull(request.verificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        String currentVerification = existing.getVerificationStatus();
        String newVerification = requestedVerification == null ? currentVerification : requestedVerification;
        if (!Objects.equals(currentVerification, newVerification)
                && !canTransitionVerification(currentVerification, newVerification))
        {
            throw new ServiceException("生产来源主体验证状态不允许从" + currentVerification + "变更为"
                    + newVerification, HttpStatus.CONFLICT);
        }
        String requestedCooperation = optionalOneOf(upperOrNull(request.cooperationStatus()),
                COOPERATION_STATUSES, "合作状态");
        String currentCooperation = existing.getCooperationStatus();
        String newCooperation = requestedCooperation == null ? currentCooperation : requestedCooperation;
        if (!Objects.equals(currentCooperation, newCooperation)
                && !canTransitionCooperation(currentCooperation, newCooperation))
        {
            throw new ServiceException("生产来源主体合作状态不允许从" + currentCooperation + "变更为"
                    + newCooperation, HttpStatus.CONFLICT);
        }
        String name = trimToNull(request.sourceName());
        if (name == null)
        {
            throw new ServiceException("生产来源主体名称不能为空");
        }
        String sourceType = optionalOneOf(upperOrNull(request.sourceType()), SOURCE_TYPES, "生产来源类型");
        if (sourceType == null)
        {
            throw new ServiceException("生产来源类型取值不合法：null");
        }
        existing.setSourceName(name);
        existing.setSourceType(sourceType);
        existing.setLegalRepresentative(trimToNull(request.legalRepresentative()));
        existing.setRegisteredAddress(trimToNull(request.registeredAddress()));
        applyUpdateRegistration(existing, request);
        existing.setVerificationStatus(newVerification);
        existing.setCooperationStatus(newCooperation);
        if (COOPERATION_ACTIVE.equals(newCooperation))
        {
            validateActivation(existing);
        }
        LocalDateTime now = LocalDateTime.now();
        int baseVersion = existing.getVersion() == null ? 1 : existing.getVersion();
        int nextVersion = baseVersion + 1;
        Long versionId = IdWorker.getId();
        Integer previousVersion = existing.getVersion();
        Long previousVersionId = existing.getCurrentVersionId();
        LocalDateTime previousUpdatedAt = existing.getUpdatedAt();
        existing.setVersion(nextVersion);
        existing.setCurrentVersionId(versionId);
        existing.setUpdatedAt(now);
        try
        {
            int rows = sourceMapper.updateById(existing);
            if (rows <= 0)
            {
                existing.setVersion(previousVersion);
                existing.setCurrentVersionId(previousVersionId);
                existing.setUpdatedAt(previousUpdatedAt);
                OptimisticLockUtils.checkUpdated(rows, "生产来源主体");
            }
            String changeReason = trimToNull(request.changeReason());
            recordSourceVersion(existing, nextVersion,
                    changeReason == null ? "修改生产来源主体" : changeReason, now, versionId);
        }
        catch (DuplicateKeyException e)
        {
            existing.setVersion(previousVersion);
            existing.setCurrentVersionId(previousVersionId);
            existing.setUpdatedAt(previousUpdatedAt);
            throw new ServiceException("生产来源主体编码或注册编号冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return SourceVO.from(existing);
    }

    @Override
    public List<SourceVersionVO> listVersions(Long sourceId)
    {
        ScmSupplierSource source = requireSource(sourceId);
        List<ScmSupplierSourceVersion> versions = versionMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierSourceVersion>()
                        .eq(ScmSupplierSourceVersion::getSourceId, source.getId())
                        .orderByDesc(ScmSupplierSourceVersion::getVersionNo)
                        .orderByDesc(ScmSupplierSourceVersion::getId));
        return versions == null ? List.of() : versions.stream().map(SourceVersionVO::from).toList();
    }

    private ScmSupplierSource requireSource(Long sourceId)
    {
        if (sourceId == null)
        {
            throw new ServiceException("生产来源主体ID不能为空");
        }
        ScmSupplierSource source = sourceMapper.selectById(sourceId);
        if (source == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        return source;
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private void applyCreateRegistration(ScmSupplierSource target, ScmSupplierSourceDtos.SaveRequest request)
    {
        String country = upperOrNull(request.registrationCountryCode());
        if (country != null && country.length() != 2)
        {
            throw new ServiceException("注册国家/地区代码必须为2位");
        }
        String normalizedNo = trimToNull(request.registrationNo());
        if (normalizedNo == null)
        {
            if (country != null)
            {
                throw new ServiceException("填写注册国家/地区时必须同时填写注册编号");
            }
            target.setRegistrationCountryCode(null);
            target.setRegistrationNoEncrypted(null);
            target.setRegistrationNoHash(null);
            return;
        }
        if (country == null)
        {
            throw new ServiceException("填写注册编号时必须同时填写注册国家/地区");
        }
        String hash = registrationCipher.hash(normalizedNo);
        checkDuplicateRegistration(country, hash, null);
        target.setRegistrationCountryCode(country);
        target.setRegistrationNoEncrypted(registrationCipher.encrypt(normalizedNo));
        target.setRegistrationNoHash(hash);
    }

    private void applyUpdateRegistration(ScmSupplierSource target, ScmSupplierSourceDtos.SaveRequest request)
    {
        String country = upperOrNull(request.registrationCountryCode());
        if (country != null && country.length() != 2)
        {
            throw new ServiceException("注册国家/地区代码必须为2位");
        }
        String rawNo = request.registrationNo();
        if (rawNo != null)
        {
            String normalizedNo = trimToNull(rawNo);
            if (normalizedNo == null)
            {
                target.setRegistrationCountryCode(null);
                target.setRegistrationNoEncrypted(null);
                target.setRegistrationNoHash(null);
                return;
            }
            if (country == null)
            {
                throw new ServiceException("填写注册编号时必须同时填写注册国家/地区");
            }
            String hash = registrationCipher.hash(normalizedNo);
            checkDuplicateRegistration(country, hash, target.getId());
            target.setRegistrationCountryCode(country);
            target.setRegistrationNoEncrypted(registrationCipher.encrypt(normalizedNo));
            target.setRegistrationNoHash(hash);
            return;
        }
        if (country == null)
        {
            return;
        }
        if (target.getRegistrationNoHash() == null)
        {
            throw new ServiceException("填写注册国家/地区时必须同时填写注册编号");
        }
        checkDuplicateRegistration(country, target.getRegistrationNoHash(), target.getId());
        target.setRegistrationCountryCode(country);
    }

    private void checkDuplicateRegistration(String country, String hash, Long excludeId)
    {
        LambdaQueryWrapper<ScmSupplierSource> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScmSupplierSource::getRegistrationCountryCode, country)
                .eq(ScmSupplierSource::getRegistrationNoHash, hash);
        if (excludeId != null)
        {
            wrapper.ne(ScmSupplierSource::getId, excludeId);
        }
        Long count = sourceMapper.selectCount(wrapper);
        if (count != null && count > 0)
        {
            throw new ServiceException("该注册编号已存在对应生产来源主体，请勿重复建档");
        }
    }

    private void validateActivation(ScmSupplierSource source)
    {
        if (!VERIFICATION_VERIFIED.equals(source.getVerificationStatus()))
        {
            throw new ServiceException("生产来源主体启用前必须完成验证");
        }
        if (source.getRegistrationNoHash() == null || source.getRegistrationCountryCode() == null)
        {
            throw new ServiceException("启用生产来源主体必须填写注册国家/地区和注册编号");
        }
    }

    private void recordSourceVersion(ScmSupplierSource source, int versionNo, String changeReason,
            LocalDateTime now, Long versionId)
    {
        Map<String, Object> sourceSnapshot = new LinkedHashMap<>();
        sourceSnapshot.put("id", source.getId());
        sourceSnapshot.put("sourceCode", source.getSourceCode());
        sourceSnapshot.put("sourceName", source.getSourceName());
        sourceSnapshot.put("sourceType", source.getSourceType());
        sourceSnapshot.put("registrationCountryCode", source.getRegistrationCountryCode());
        sourceSnapshot.put("hasRegistrationNo", source.getRegistrationNoHash() != null);
        sourceSnapshot.put("legalRepresentative", source.getLegalRepresentative());
        sourceSnapshot.put("registeredAddress", source.getRegisteredAddress());
        sourceSnapshot.put("verificationStatus", source.getVerificationStatus());
        sourceSnapshot.put("cooperationStatus", source.getCooperationStatus());
        sourceSnapshot.put("currentVersionId", source.getCurrentVersionId());
        sourceSnapshot.put("version", source.getVersion());
        sourceSnapshot.put("createdAt", formatTime(source.getCreatedAt()));
        sourceSnapshot.put("updatedAt", formatTime(source.getUpdatedAt()));
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("snapshotSchemaVersion", SNAPSHOT_SCHEMA_VERSION);
        root.put("source", sourceSnapshot);
        ScmSnapshotSupport.Snapshot snapshot = ScmSnapshotSupport.build(root);
        ScmSupplierSourceVersion version = new ScmSupplierSourceVersion();
        version.setId(versionId);
        version.setSourceId(source.getId());
        version.setVersionNo(versionNo);
        version.setSourceSnapshot(snapshot.json());
        version.setSnapshotSchemaVersion(SNAPSHOT_SCHEMA_VERSION);
        version.setSnapshotDigest(snapshot.digest());
        version.setChangeReason(changeReason);
        version.setEffectiveAt(now);
        version.setCreatedAt(now);
        versionMapper.insert(version);
    }

    private static String formatTime(LocalDateTime time)
    {
        return time == null ? null : SNAPSHOT_TIME_FORMAT.format(time);
    }
}
