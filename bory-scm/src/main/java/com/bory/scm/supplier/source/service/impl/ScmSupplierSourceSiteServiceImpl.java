package com.bory.scm.supplier.source.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_ACTIVE;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.COOPERATION_TERMINATED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.SITE_ACTIVE;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.SITE_CLOSED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.SITE_CREATE_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.SITE_DRAFT;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.SITE_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_STATUSES;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_UNVERIFIED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.VERIFICATION_VERIFIED;
import static com.bory.scm.supplier.source.constants.ScmSupplierSourceConstants.canTransitionSite;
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
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSiteVersion;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteVersionMapper;
import com.bory.scm.supplier.source.service.IScmSupplierSourceSiteService;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SiteVO;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SiteVersionVO;

@Service
public class ScmSupplierSourceSiteServiceImpl implements IScmSupplierSourceSiteService
{
    private static final int SNAPSHOT_SCHEMA_VERSION = 1;
    private static final DateTimeFormatter SNAPSHOT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ScmSupplierSourceMapper sourceMapper;
    private final ScmSupplierSourceSiteMapper siteMapper;
    private final ScmSupplierSourceSiteVersionMapper versionMapper;
    private final ScmNumberService numberService;

    public ScmSupplierSourceSiteServiceImpl(ScmSupplierSourceMapper sourceMapper,
            ScmSupplierSourceSiteMapper siteMapper,
            ScmSupplierSourceSiteVersionMapper versionMapper,
            ScmNumberService numberService)
    {
        this.sourceMapper = sourceMapper;
        this.siteMapper = siteMapper;
        this.versionMapper = versionMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<SiteVO> page(Page<ScmSupplierSourceSite> page, ScmSupplierSourceDtos.SiteQuery query)
    {
        ScmSupplierSourceDtos.SiteQuery q = query == null ? new ScmSupplierSourceDtos.SiteQuery() : query;
        if (q.getSourceId() == null)
        {
            throw new ServiceException("生产来源主体ID不能为空");
        }
        ScmSupplierSource source = sourceMapper.selectById(q.getSourceId());
        if (source == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        String siteStatus = optionalOneOf(upperOrNull(q.getSiteStatus()), SITE_STATUSES, "生产地点状态");
        String verificationStatus = optionalOneOf(upperOrNull(q.getVerificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        LambdaQueryWrapper<ScmSupplierSourceSite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScmSupplierSourceSite::getSourceId, q.getSourceId());
        if (siteStatus != null)
        {
            wrapper.eq(ScmSupplierSourceSite::getSiteStatus, siteStatus);
        }
        if (verificationStatus != null)
        {
            wrapper.eq(ScmSupplierSourceSite::getVerificationStatus, verificationStatus);
        }
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierSourceSite::getSourceSiteCode, keyword)
                    .or().like(ScmSupplierSourceSite::getSourceSiteName, keyword));
        }
        wrapper.orderByDesc(ScmSupplierSourceSite::getCreatedAt)
                .orderByDesc(ScmSupplierSourceSite::getId);
        IPage<ScmSupplierSourceSite> result = siteMapper.selectPage(page, wrapper);
        Page<SiteVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<ScmSupplierSourceSite> records = result.getRecords() == null ? List.of() : result.getRecords();
        voPage.setRecords(records.stream().map(SiteVO::from).toList());
        return voPage;
    }

    @Override
    public SiteVO detail(Long siteId)
    {
        return SiteVO.from(requireSite(siteId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SiteVO create(ScmSupplierSourceDtos.SiteSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("生产地点信息不能为空");
        }
        if (request.sourceId() == null)
        {
            throw new ServiceException("生产来源主体ID不能为空");
        }
        ScmSupplierSource source = sourceMapper.selectByIdForUpdate(request.sourceId());
        if (source == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        if (COOPERATION_TERMINATED.equals(source.getCooperationStatus()))
        {
            throw new ServiceException("生产来源主体已终止合作，不能新增生产地点");
        }
        String requestedStatus = optionalOneOf(upperOrNull(request.siteStatus()), SITE_STATUSES, "生产地点状态");
        String siteStatus = requestedStatus == null ? SITE_DRAFT : requestedStatus;
        if (!SITE_CREATE_STATUSES.contains(siteStatus))
        {
            throw new ServiceException("新建生产地点状态只能是草稿、待审核或启用");
        }
        String requestedVerification = optionalOneOf(upperOrNull(request.verificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        String verificationStatus = requestedVerification == null ? VERIFICATION_UNVERIFIED : requestedVerification;
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierSourceSite site = new ScmSupplierSourceSite();
        site.setId(IdWorker.getId());
        site.setSourceId(source.getId());
        applySiteFields(site, request);
        site.setVerificationStatus(verificationStatus);
        site.setSiteStatus(siteStatus);
        site.setVersion(1);
        Long versionId = IdWorker.getId();
        site.setCurrentVersionId(versionId);
        site.setCreatedAt(now);
        if (SITE_ACTIVE.equals(siteStatus))
        {
            validateActivation(source, site);
        }
        site.setSourceSiteCode(numberService.next("SCM_SOURCE_SITE", site.getId()));
        try
        {
            siteMapper.insert(site);
            String changeReason = trimToNull(request.changeReason());
            recordSiteVersion(site, 1, changeReason == null ? "新增生产地点" : changeReason, now, versionId);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("生产地点编码或版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return SiteVO.from(site);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SiteVO update(Long siteId, ScmSupplierSourceDtos.SiteSaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (siteId == null)
        {
            throw new ServiceException("生产地点ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("生产地点信息不能为空");
        }
        ScmSupplierSourceSite snapshot = siteMapper.selectById(siteId);
        if (snapshot == null)
        {
            throw new ServiceException("生产地点不存在", HttpStatus.NOT_FOUND);
        }
        if (request.sourceId() != null && !request.sourceId().equals(snapshot.getSourceId()))
        {
            throw new ServiceException("生产地点归属于其他生产来源主体");
        }
        ScmSupplierSource source = sourceMapper.selectByIdForUpdate(snapshot.getSourceId());
        if (source == null)
        {
            throw new ServiceException("生产来源主体不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierSourceSite existing = siteMapper.selectByIdForUpdate(siteId);
        if (existing == null)
        {
            throw new ServiceException("生产地点不存在", HttpStatus.NOT_FOUND);
        }
        if (SITE_CLOSED.equals(existing.getSiteStatus()))
        {
            throw new ServiceException("已关闭的生产地点不允许修改", HttpStatus.CONFLICT);
        }
        OptimisticLockUtils.requireVersion(request.version(), "生产地点");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("生产地点已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
        String requestedStatus = optionalOneOf(upperOrNull(request.siteStatus()), SITE_STATUSES, "生产地点状态");
        String currentStatus = existing.getSiteStatus();
        String newStatus = requestedStatus == null ? currentStatus : requestedStatus;
        if (!Objects.equals(currentStatus, newStatus) && !canTransitionSite(currentStatus, newStatus))
        {
            throw new ServiceException("生产地点状态不允许从" + currentStatus + "变更为" + newStatus,
                    HttpStatus.CONFLICT);
        }
        String requestedVerification = optionalOneOf(upperOrNull(request.verificationStatus()),
                VERIFICATION_STATUSES, "验证状态");
        String currentVerification = existing.getVerificationStatus();
        String newVerification = requestedVerification == null ? currentVerification : requestedVerification;
        if (!Objects.equals(currentVerification, newVerification)
                && !canTransitionVerification(currentVerification, newVerification))
        {
            throw new ServiceException("生产地点验证状态不允许从" + currentVerification + "变更为"
                    + newVerification, HttpStatus.CONFLICT);
        }
        if (COOPERATION_TERMINATED.equals(source.getCooperationStatus()) && !SITE_CLOSED.equals(newStatus))
        {
            throw new ServiceException("生产来源主体已终止合作，生产地点仅允许关闭");
        }
        applySiteFields(existing, request);
        existing.setSiteStatus(newStatus);
        existing.setVerificationStatus(newVerification);
        if (SITE_ACTIVE.equals(newStatus))
        {
            validateActivation(source, existing);
        }
        LocalDateTime now = LocalDateTime.now();
        int baseVersion = existing.getVersion() == null ? 1 : existing.getVersion();
        int nextVersion = baseVersion + 1;
        Long versionId = IdWorker.getId();
        Integer previousVersion = existing.getVersion();
        Long previousVersionId = existing.getCurrentVersionId();
        existing.setVersion(nextVersion);
        existing.setCurrentVersionId(versionId);
        try
        {
            int rows = siteMapper.updateById(existing);
            if (rows <= 0)
            {
                existing.setVersion(previousVersion);
                existing.setCurrentVersionId(previousVersionId);
                OptimisticLockUtils.checkUpdated(rows, "生产地点");
            }
            String changeReason = trimToNull(request.changeReason());
            recordSiteVersion(existing, nextVersion, changeReason == null ? "修改生产地点" : changeReason,
                    now, versionId);
        }
        catch (DuplicateKeyException e)
        {
            existing.setVersion(previousVersion);
            existing.setCurrentVersionId(previousVersionId);
            throw new ServiceException("生产地点编码或版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return SiteVO.from(existing);
    }

    @Override
    public List<SiteVersionVO> listVersions(Long siteId)
    {
        ScmSupplierSourceSite site = requireSite(siteId);
        List<ScmSupplierSourceSiteVersion> versions = versionMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierSourceSiteVersion>()
                        .eq(ScmSupplierSourceSiteVersion::getSourceSiteId, site.getId())
                        .orderByDesc(ScmSupplierSourceSiteVersion::getVersionNo)
                        .orderByDesc(ScmSupplierSourceSiteVersion::getId));
        return versions == null ? List.of() : versions.stream().map(SiteVersionVO::from).toList();
    }

    private ScmSupplierSourceSite requireSite(Long siteId)
    {
        if (siteId == null)
        {
            throw new ServiceException("生产地点ID不能为空");
        }
        ScmSupplierSourceSite site = siteMapper.selectById(siteId);
        if (site == null)
        {
            throw new ServiceException("生产地点不存在", HttpStatus.NOT_FOUND);
        }
        return site;
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private void applySiteFields(ScmSupplierSourceSite target, ScmSupplierSourceDtos.SiteSaveRequest request)
    {
        String name = trimToNull(request.sourceSiteName());
        if (name == null)
        {
            throw new ServiceException("生产地点名称不能为空");
        }
        target.setSourceSiteName(name);
        String country = upperOrNull(request.countryCode());
        if (country != null && country.length() != 2)
        {
            throw new ServiceException("国家/地区代码必须为2位");
        }
        target.setCountryCode(country);
        target.setProvince(trimToNull(request.province()));
        target.setCity(trimToNull(request.city()));
        target.setAddress(trimToNull(request.address()));
        target.setProductionScope(trimToNull(request.productionScope()));
    }

    private void validateActivation(ScmSupplierSource source, ScmSupplierSourceSite site)
    {
        if (!VERIFICATION_VERIFIED.equals(source.getVerificationStatus())
                || !COOPERATION_ACTIVE.equals(source.getCooperationStatus()))
        {
            throw new ServiceException("生产来源主体未审核通过或合作未生效，不能启用生产地点");
        }
        if (!VERIFICATION_VERIFIED.equals(site.getVerificationStatus()))
        {
            throw new ServiceException("生产地点验证通过后才能启用");
        }
        if (site.getCountryCode() == null || site.getCity() == null
                || site.getAddress() == null || site.getProductionScope() == null)
        {
            throw new ServiceException("启用生产地点必须填写完整的国家/地区、城市、地址和生产范围");
        }
    }

    private void recordSiteVersion(ScmSupplierSourceSite site, int versionNo, String changeReason,
            LocalDateTime now, Long versionId)
    {
        Map<String, Object> siteSnapshot = new LinkedHashMap<>();
        siteSnapshot.put("id", site.getId());
        siteSnapshot.put("sourceId", site.getSourceId());
        siteSnapshot.put("sourceSiteCode", site.getSourceSiteCode());
        siteSnapshot.put("sourceSiteName", site.getSourceSiteName());
        siteSnapshot.put("countryCode", site.getCountryCode());
        siteSnapshot.put("province", site.getProvince());
        siteSnapshot.put("city", site.getCity());
        siteSnapshot.put("address", site.getAddress());
        siteSnapshot.put("productionScope", site.getProductionScope());
        siteSnapshot.put("verificationStatus", site.getVerificationStatus());
        siteSnapshot.put("siteStatus", site.getSiteStatus());
        siteSnapshot.put("currentVersionId", site.getCurrentVersionId());
        siteSnapshot.put("version", site.getVersion());
        siteSnapshot.put("createdAt", formatTime(site.getCreatedAt()));
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("snapshotSchemaVersion", SNAPSHOT_SCHEMA_VERSION);
        root.put("site", siteSnapshot);
        ScmSnapshotSupport.Snapshot snapshot = ScmSnapshotSupport.build(root);
        ScmSupplierSourceSiteVersion version = new ScmSupplierSourceSiteVersion();
        version.setId(versionId);
        version.setSourceSiteId(site.getId());
        version.setVersionNo(versionNo);
        version.setSiteSnapshot(snapshot.json());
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
