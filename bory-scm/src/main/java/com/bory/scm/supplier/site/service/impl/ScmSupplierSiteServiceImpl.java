package com.bory.scm.supplier.site.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.COOPERATION_ACTIVE;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.COOPERATION_TERMINATED;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_NO;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_YES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;
import static com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants.CREATE_STATUSES;
import static com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants.STATUSES;
import static com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants.STATUS_ACTIVE;
import static com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants.STATUS_CLOSED;
import static com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants.STATUS_DRAFT;
import static com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants.USAGE_CODES;
import static com.bory.scm.supplier.site.constants.ScmSupplierSiteConstants.canTransition;

import java.math.BigDecimal;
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
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.site.domain.ScmSupplierSite;
import com.bory.scm.supplier.site.domain.ScmSupplierSiteUsage;
import com.bory.scm.supplier.site.domain.ScmSupplierSiteVersion;
import com.bory.scm.supplier.site.dto.ScmSupplierSiteDtos;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteMapper;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteUsageMapper;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteVersionMapper;
import com.bory.scm.supplier.site.service.IScmSupplierSiteService;
import com.bory.scm.supplier.site.vo.ScmSupplierSiteVOs.SiteUsageVO;
import com.bory.scm.supplier.site.vo.ScmSupplierSiteVOs.SiteVO;
import com.bory.scm.supplier.site.vo.ScmSupplierSiteVOs.SiteVersionVO;

@Service
public class ScmSupplierSiteServiceImpl implements IScmSupplierSiteService
{
    private static final int SNAPSHOT_SCHEMA_VERSION = 1;
    private static final DateTimeFormatter SNAPSHOT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final BigDecimal LONGITUDE_MIN = new BigDecimal("-180");
    private static final BigDecimal LONGITUDE_MAX = new BigDecimal("180");
    private static final BigDecimal LATITUDE_MIN = new BigDecimal("-90");
    private static final BigDecimal LATITUDE_MAX = new BigDecimal("90");
    private static final Comparator<SiteUsageVO> SITE_USAGE_ORDER = Comparator
            .comparing((SiteUsageVO u) -> u.isPrimary() == null ? FLAG_NO : u.isPrimary())
            .reversed()
            .thenComparing(u -> u.usageCode() == null ? "" : u.usageCode());

    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierSiteMapper siteMapper;
    private final ScmSupplierSiteUsageMapper usageMapper;
    private final ScmSupplierSiteVersionMapper versionMapper;
    private final ScmNumberService numberService;

    public ScmSupplierSiteServiceImpl(ScmSupplierMapper supplierMapper,
            ScmSupplierSiteMapper siteMapper,
            ScmSupplierSiteUsageMapper usageMapper,
            ScmSupplierSiteVersionMapper versionMapper,
            ScmNumberService numberService)
    {
        this.supplierMapper = supplierMapper;
        this.siteMapper = siteMapper;
        this.usageMapper = usageMapper;
        this.versionMapper = versionMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<SiteVO> page(Page<ScmSupplierSite> page, ScmSupplierSiteDtos.Query query)
    {
        ScmSupplierSiteDtos.Query q = query == null ? new ScmSupplierSiteDtos.Query() : query;
        if (q.getSupplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(q.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        String status = optionalOneOf(upperOrNull(q.getStatus()), STATUSES, "地点状态");
        String usageCode = optionalOneOf(upperOrNull(q.getUsageCode()), USAGE_CODES, "地点用途编码");
        LambdaQueryWrapper<ScmSupplierSite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScmSupplierSite::getSupplierId, q.getSupplierId());
        if (status != null)
        {
            wrapper.eq(ScmSupplierSite::getStatus, status);
        }
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierSite::getSiteCode, keyword)
                    .or().like(ScmSupplierSite::getSiteName, keyword));
        }
        if (usageCode != null)
        {
            List<ScmSupplierSiteUsage> usageRows = usageMapper.selectList(
                    new LambdaQueryWrapper<ScmSupplierSiteUsage>()
                            .select(ScmSupplierSiteUsage::getSupplierSiteId)
                            .eq(ScmSupplierSiteUsage::getUsageCode, usageCode)
                            .eq(ScmSupplierSiteUsage::getIsCurrent, FLAG_YES));
            List<Long> siteIds = usageRows == null ? List.of()
                    : usageRows.stream().filter(Objects::nonNull)
                            .map(ScmSupplierSiteUsage::getSupplierSiteId)
                            .filter(Objects::nonNull).distinct().toList();
            if (siteIds.isEmpty())
            {
                Page<SiteVO> empty = new Page<>(page.getCurrent(), page.getSize(), 0);
                empty.setRecords(List.of());
                return empty;
            }
            wrapper.in(ScmSupplierSite::getId, siteIds);
        }
        wrapper.orderByDesc(ScmSupplierSite::getCreatedAt)
                .orderByDesc(ScmSupplierSite::getId);
        IPage<ScmSupplierSite> result = siteMapper.selectPage(page, wrapper);
        Page<SiteVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<ScmSupplierSite> records = result.getRecords() == null ? List.of() : result.getRecords();
        if (records.isEmpty())
        {
            voPage.setRecords(List.of());
            return voPage;
        }
        List<Long> recordIds = records.stream().map(ScmSupplierSite::getId)
                .filter(Objects::nonNull).toList();
        Map<Long, List<SiteUsageVO>> usageMap = loadCurrentUsageVOMap(recordIds);
        voPage.setRecords(records.stream()
                .map(site -> SiteVO.from(site, usageMap.getOrDefault(site.getId(), List.of())))
                .toList());
        return voPage;
    }

    @Override
    public SiteVO detail(Long siteId)
    {
        ScmSupplierSite site = requireSite(siteId);
        List<SiteUsageVO> usages = loadCurrentUsageVOMap(List.of(site.getId()))
                .getOrDefault(site.getId(), List.of());
        return SiteVO.from(site, usages);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SiteVO create(ScmSupplierSiteDtos.SaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("供应商地点信息不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(request.supplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (COOPERATION_TERMINATED.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商已终止合作，不能新增地点");
        }
        String requestedStatus = optionalOneOf(upperOrNull(request.status()), STATUSES, "地点状态");
        String status = requestedStatus == null ? STATUS_DRAFT : requestedStatus;
        if (!CREATE_STATUSES.contains(status))
        {
            throw new ServiceException("新建供应商地点状态只能是草稿、待审核或启用");
        }
        List<UsagePlan> plans = request.usages() == null ? List.of() : prepareUsagePlans(request.usages());
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierSite site = new ScmSupplierSite();
        site.setId(IdWorker.getId());
        site.setSupplierId(supplier.getId());
        applySiteFields(site, request);
        site.setStatus(status);
        site.setVersion(1);
        Long versionId = IdWorker.getId();
        site.setCurrentVersionId(versionId);
        site.setCreatedAt(now);
        site.setUpdatedAt(now);
        if (STATUS_ACTIVE.equals(status))
        {
            validateActivation(supplier, site, plans.size());
        }
        site.setSiteCode(numberService.next("SCM_SUPPLIER_SITE", site.getId()));
        List<SiteUsageVO> usageVOs = new ArrayList<>();
        try
        {
            siteMapper.insert(site);
            for (UsagePlan plan : plans)
            {
                ScmSupplierSiteUsage usage = newUsage(site.getId(), plan.usageCode, plan.isPrimary, now);
                usageMapper.insert(usage);
                usageVOs.add(SiteUsageVO.from(usage));
            }
            usageVOs.sort(SITE_USAGE_ORDER);
            String changeReason = trimToNull(request.changeReason());
            recordSiteVersion(site, usageVOs, 1, changeReason == null ? "新增地点" : changeReason, now, versionId);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("地点编码或用途关系冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return SiteVO.from(site, usageVOs);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SiteVO update(Long siteId, ScmSupplierSiteDtos.SaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (siteId == null)
        {
            throw new ServiceException("地点ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("供应商地点信息不能为空");
        }
        ScmSupplierSite snapshot = siteMapper.selectById(siteId);
        if (snapshot == null)
        {
            throw new ServiceException("供应商地点不存在", HttpStatus.NOT_FOUND);
        }
        if (request.supplierId() != null && !request.supplierId().equals(snapshot.getSupplierId()))
        {
            throw new ServiceException("地点归属于其他供应商");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(snapshot.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        ScmSupplierSite existing = siteMapper.selectByIdForUpdate(siteId);
        if (existing == null)
        {
            throw new ServiceException("供应商地点不存在", HttpStatus.NOT_FOUND);
        }
        if (STATUS_CLOSED.equals(existing.getStatus()))
        {
            throw new ServiceException("已关闭的供应商地点不允许修改", HttpStatus.CONFLICT);
        }
        OptimisticLockUtils.requireVersion(request.version(), "供应商地点");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("供应商地点已被他人修改，请刷新后重试", HttpStatus.CONFLICT);
        }
        String requestedStatus = optionalOneOf(upperOrNull(request.status()), STATUSES, "地点状态");
        String currentStatus = existing.getStatus();
        String newStatus = requestedStatus == null ? currentStatus : requestedStatus;
        if (!Objects.equals(currentStatus, newStatus) && !canTransition(currentStatus, newStatus))
        {
            throw new ServiceException("供应商地点状态不允许从" + currentStatus + "变更为" + newStatus,
                    HttpStatus.CONFLICT);
        }
        if (COOPERATION_TERMINATED.equals(supplier.getCooperationStatus()) && !STATUS_CLOSED.equals(newStatus))
        {
            throw new ServiceException("供应商已终止合作，地点仅允许关闭");
        }
        LocalDateTime now = LocalDateTime.now();
        applySiteFields(existing, request);
        List<ScmSupplierSiteUsage> currentUsages = usageMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierSiteUsage>()
                        .eq(ScmSupplierSiteUsage::getSupplierSiteId, siteId)
                        .eq(ScmSupplierSiteUsage::getIsCurrent, FLAG_YES)
                        .orderByDesc(ScmSupplierSiteUsage::getIsPrimary)
                        .orderByAsc(ScmSupplierSiteUsage::getUsageCode)
                        .orderByAsc(ScmSupplierSiteUsage::getId));
        if (currentUsages == null)
        {
            currentUsages = List.of();
        }
        List<UsagePlan> plans = null;
        if (STATUS_CLOSED.equals(newStatus))
        {
            if (request.usages() != null && !request.usages().isEmpty())
            {
                throw new ServiceException("关闭地点时不能设置用途");
            }
        }
        else if (request.usages() != null)
        {
            plans = prepareUsagePlans(request.usages());
        }
        if (STATUS_ACTIVE.equals(newStatus))
        {
            int usageCount = plans != null ? plans.size() : currentUsages.size();
            validateActivation(supplier, existing, usageCount);
        }
        int baseVersion = existing.getVersion() == null ? 1 : existing.getVersion();
        int nextVersion = baseVersion + 1;
        Long versionId = IdWorker.getId();
        existing.setStatus(newStatus);
        existing.setVersion(nextVersion);
        existing.setCurrentVersionId(versionId);
        existing.setUpdatedAt(now);
        List<SiteUsageVO> usageVOs;
        try
        {
            int rows = siteMapper.updateById(existing);
            OptimisticLockUtils.checkUpdated(rows, "供应商地点");
            if (STATUS_CLOSED.equals(newStatus))
            {
                usageMapper.expireCurrentBySite(siteId, now);
                usageVOs = List.of();
            }
            else if (plans != null)
            {
                usageVOs = applyUsagePlans(siteId, currentUsages, plans, now);
            }
            else
            {
                usageVOs = currentUsages.stream().map(SiteUsageVO::from)
                        .collect(Collectors.toCollection(ArrayList::new));
                usageVOs.sort(SITE_USAGE_ORDER);
            }
            String changeReason = trimToNull(request.changeReason());
            recordSiteVersion(existing, usageVOs, nextVersion, changeReason == null ? "修改地点" : changeReason,
                    now, versionId);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("地点编码或用途关系冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        return SiteVO.from(existing, usageVOs);
    }

    @Override
    public List<SiteVersionVO> listVersions(Long siteId)
    {
        ScmSupplierSite site = requireSite(siteId);
        List<ScmSupplierSiteVersion> versions = versionMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierSiteVersion>()
                        .eq(ScmSupplierSiteVersion::getSupplierSiteId, site.getId())
                        .orderByDesc(ScmSupplierSiteVersion::getVersionNo)
                        .orderByDesc(ScmSupplierSiteVersion::getId));
        return versions == null ? List.of() : versions.stream().map(SiteVersionVO::from).toList();
    }

    @Override
    public List<SiteUsageVO> listUsages(Long siteId, boolean includeHistory)
    {
        ScmSupplierSite site = requireSite(siteId);
        LambdaQueryWrapper<ScmSupplierSiteUsage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScmSupplierSiteUsage::getSupplierSiteId, site.getId());
        if (includeHistory)
        {
            wrapper.orderByDesc(ScmSupplierSiteUsage::getIsCurrent)
                    .orderByDesc(ScmSupplierSiteUsage::getEffectiveAt)
                    .orderByDesc(ScmSupplierSiteUsage::getId);
        }
        else
        {
            wrapper.eq(ScmSupplierSiteUsage::getIsCurrent, FLAG_YES)
                    .orderByDesc(ScmSupplierSiteUsage::getIsPrimary)
                    .orderByAsc(ScmSupplierSiteUsage::getUsageCode)
                    .orderByAsc(ScmSupplierSiteUsage::getId);
        }
        List<ScmSupplierSiteUsage> rows = usageMapper.selectList(wrapper);
        return rows == null ? List.of() : rows.stream().map(SiteUsageVO::from).toList();
    }

    private ScmSupplierSite requireSite(Long siteId)
    {
        if (siteId == null)
        {
            throw new ServiceException("地点ID不能为空");
        }
        ScmSupplierSite site = siteMapper.selectById(siteId);
        if (site == null)
        {
            throw new ServiceException("供应商地点不存在", HttpStatus.NOT_FOUND);
        }
        return site;
    }

    private Map<Long, List<SiteUsageVO>> loadCurrentUsageVOMap(Collection<Long> siteIds)
    {
        if (siteIds == null || siteIds.isEmpty())
        {
            return Map.of();
        }
        List<Long> ids = siteIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty())
        {
            return Map.of();
        }
        List<ScmSupplierSiteUsage> rows = usageMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierSiteUsage>()
                        .in(ScmSupplierSiteUsage::getSupplierSiteId, ids)
                        .eq(ScmSupplierSiteUsage::getIsCurrent, FLAG_YES)
                        .orderByDesc(ScmSupplierSiteUsage::getIsPrimary)
                        .orderByAsc(ScmSupplierSiteUsage::getUsageCode)
                        .orderByAsc(ScmSupplierSiteUsage::getId));
        if (rows == null || rows.isEmpty())
        {
            return Map.of();
        }
        Map<Long, List<SiteUsageVO>> grouped = new LinkedHashMap<>();
        for (ScmSupplierSiteUsage row : rows)
        {
            if (row == null || row.getSupplierSiteId() == null)
            {
                continue;
            }
            grouped.computeIfAbsent(row.getSupplierSiteId(), k -> new ArrayList<>())
                    .add(SiteUsageVO.from(row));
        }
        grouped.values().forEach(list -> list.sort(SITE_USAGE_ORDER));
        return grouped;
    }

    private void applySiteFields(ScmSupplierSite target, ScmSupplierSiteDtos.SaveRequest request)
    {
        String name = trimToNull(request.siteName());
        if (name == null)
        {
            throw new ServiceException("地点名称不能为空");
        }
        target.setSiteName(name);
        String country = upperOrNull(request.countryCode());
        if (country != null && country.length() != 2)
        {
            throw new ServiceException("国家/地区代码必须为2位");
        }
        target.setCountryCode(country);
        target.setProvince(trimToNull(request.province()));
        target.setCity(trimToNull(request.city()));
        target.setDistrict(trimToNull(request.district()));
        target.setAddress(trimToNull(request.address()));
        target.setLongitude(normalizeCoordinate(request.longitude(), "经度", LONGITUDE_MIN, LONGITUDE_MAX));
        target.setLatitude(normalizeCoordinate(request.latitude(), "纬度", LATITUDE_MIN, LATITUDE_MAX));
        target.setContactName(trimToNull(request.contactName()));
        target.setContactPhone(trimToNull(request.contactPhone()));
    }

    private static BigDecimal normalizeCoordinate(BigDecimal value, String label, BigDecimal min, BigDecimal max)
    {
        if (value == null)
        {
            return null;
        }
        if (value.scale() > 8)
        {
            throw new ServiceException(label + "最多保留8位小数");
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0)
        {
            throw new ServiceException(label + "必须在" + min.toPlainString() + "到" + max.toPlainString() + "之间");
        }
        return value;
    }

    private void validateActivation(ScmSupplier supplier, ScmSupplierSite site, int usageCount)
    {
        if (!COOPERATION_ACTIVE.equals(supplier.getCooperationStatus()))
        {
            throw new ServiceException("供应商合作关系未生效，不能启用地点");
        }
        if (usageCount <= 0)
        {
            throw new ServiceException("启用地点必须至少设置一个有效用途");
        }
        if (!hasCompleteAddress(site))
        {
            throw new ServiceException("启用地点必须填写完整地址信息");
        }
    }

    private static boolean hasCompleteAddress(ScmSupplierSite site)
    {
        return site.getCountryCode() != null && site.getCity() != null && site.getAddress() != null;
    }

    private List<UsagePlan> prepareUsagePlans(List<ScmSupplierSiteDtos.UsageSelection> selections)
    {
        if (selections == null || selections.isEmpty())
        {
            return List.of();
        }
        Set<String> seen = new HashSet<>();
        List<UsagePlan> plans = new ArrayList<>();
        for (ScmSupplierSiteDtos.UsageSelection selection : selections)
        {
            if (selection == null)
            {
                throw new ServiceException("地点用途不能为空");
            }
            String code = upperOrNull(selection.usageCode());
            if (code == null)
            {
                throw new ServiceException("地点用途编码不能为空");
            }
            requireOneOf(code, USAGE_CODES, "地点用途编码");
            if (!seen.add(code))
            {
                throw new ServiceException("同一地点的用途不能重复");
            }
            int primary = requireFlag(selection.isPrimary(), "主要用途标记", FLAG_NO);
            plans.add(new UsagePlan(code, primary));
        }
        plans.sort(Comparator.comparingInt((UsagePlan p) -> p.isPrimary).reversed()
                .thenComparing(p -> p.usageCode));
        return plans;
    }

    private ScmSupplierSiteUsage newUsage(Long siteId, String usageCode, int isPrimary, LocalDateTime now)
    {
        ScmSupplierSiteUsage usage = new ScmSupplierSiteUsage();
        usage.setId(IdWorker.getId());
        usage.setSupplierSiteId(siteId);
        usage.setUsageCode(usageCode);
        usage.setIsPrimary(isPrimary);
        usage.setIsCurrent(FLAG_YES);
        usage.setEffectiveAt(now);
        usage.setExpireAt(null);
        usage.setCreatedAt(now);
        return usage;
    }

    private List<SiteUsageVO> applyUsagePlans(Long siteId, List<ScmSupplierSiteUsage> currentUsages,
            List<UsagePlan> plans, LocalDateTime now)
    {
        Map<String, ScmSupplierSiteUsage> currentByCode = new HashMap<>();
        for (ScmSupplierSiteUsage row : currentUsages)
        {
            if (row != null && row.getUsageCode() != null)
            {
                currentByCode.put(row.getUsageCode(), row);
            }
        }
        Map<String, UsagePlan> planByCode = new HashMap<>();
        for (UsagePlan plan : plans)
        {
            planByCode.put(plan.usageCode, plan);
        }
        for (ScmSupplierSiteUsage row : currentUsages)
        {
            if (row == null)
            {
                continue;
            }
            UsagePlan plan = planByCode.get(row.getUsageCode());
            if (plan == null || normalizePrimary(row.getIsPrimary()) != plan.isPrimary)
            {
                usageMapper.expireById(row.getId(), now);
            }
        }
        List<SiteUsageVO> result = new ArrayList<>();
        for (UsagePlan plan : plans)
        {
            ScmSupplierSiteUsage existing = currentByCode.get(plan.usageCode);
            if (existing != null && normalizePrimary(existing.getIsPrimary()) == plan.isPrimary)
            {
                result.add(SiteUsageVO.from(existing));
            }
            else
            {
                ScmSupplierSiteUsage inserted = newUsage(siteId, plan.usageCode, plan.isPrimary, now);
                usageMapper.insert(inserted);
                result.add(SiteUsageVO.from(inserted));
            }
        }
        result.sort(SITE_USAGE_ORDER);
        return result;
    }

    private static int normalizePrimary(Integer value)
    {
        return value == null ? FLAG_NO : value;
    }

    private void recordSiteVersion(ScmSupplierSite site, List<SiteUsageVO> usages, int versionNo,
            String changeReason, LocalDateTime now, Long versionId)
    {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("snapshotSchemaVersion", SNAPSHOT_SCHEMA_VERSION);
        Map<String, Object> siteMap = new LinkedHashMap<>();
        siteMap.put("id", site.getId());
        siteMap.put("supplierId", site.getSupplierId());
        siteMap.put("siteCode", site.getSiteCode());
        siteMap.put("siteName", site.getSiteName());
        siteMap.put("countryCode", site.getCountryCode());
        siteMap.put("province", site.getProvince());
        siteMap.put("city", site.getCity());
        siteMap.put("district", site.getDistrict());
        siteMap.put("address", site.getAddress());
        siteMap.put("longitude", site.getLongitude());
        siteMap.put("latitude", site.getLatitude());
        siteMap.put("contactName", site.getContactName());
        siteMap.put("contactPhone", site.getContactPhone());
        siteMap.put("status", site.getStatus());
        siteMap.put("currentVersionId", site.getCurrentVersionId());
        siteMap.put("version", site.getVersion());
        siteMap.put("createdAt", formatTime(site.getCreatedAt()));
        siteMap.put("updatedAt", formatTime(site.getUpdatedAt()));
        root.put("site", siteMap);
        List<Map<String, Object>> usageList = new ArrayList<>();
        if (usages != null)
        {
            for (SiteUsageVO usage : usages)
            {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("usageId", usage.id());
                item.put("supplierSiteId", usage.supplierSiteId());
                item.put("usageCode", usage.usageCode());
                item.put("isPrimary", usage.isPrimary());
                item.put("isCurrent", usage.isCurrent());
                item.put("effectiveAt", formatTime(usage.effectiveAt()));
                item.put("expireAt", formatTime(usage.expireAt()));
                item.put("createdAt", formatTime(usage.createdAt()));
                usageList.add(item);
            }
        }
        root.put("usages", usageList);
        ScmSnapshotSupport.Snapshot snapshot = ScmSnapshotSupport.build(root);
        ScmSupplierSiteVersion version = new ScmSupplierSiteVersion();
        version.setId(versionId);
        version.setSupplierSiteId(site.getId());
        version.setVersionNo(versionNo);
        version.setChangeReason(changeReason);
        version.setSiteSnapshot(snapshot.json());
        version.setSnapshotSchemaVersion(SNAPSHOT_SCHEMA_VERSION);
        version.setSnapshotDigest(snapshot.digest());
        version.setEffectiveAt(now);
        version.setCreatedAt(now);
        versionMapper.insert(version);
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

    private static final class UsagePlan
    {
        private final String usageCode;
        private final int isPrimary;

        private UsagePlan(String usageCode, int isPrimary)
        {
            this.usageCode = usageCode;
            this.isPrimary = isPrimary;
        }
    }
}
