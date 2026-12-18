package com.bory.gad.site.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.gad.site.constants.SiteV2Constants;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.domain.SiteChangeLog;
import com.bory.gad.site.domain.SiteUsage;
import com.bory.gad.site.domain.dto.SiteFormDTO;
import com.bory.gad.site.domain.dto.SiteMoveDTO;
import com.bory.gad.site.domain.dto.SiteUsageDTO;
import com.bory.gad.site.domain.vo.SiteExcelVO;
import com.bory.gad.site.domain.vo.SiteReferenceItem;
import com.bory.gad.site.domain.vo.SiteTreeVO;
import com.bory.gad.site.mapper.SiteChangeLogMapper;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.gad.site.mapper.SiteUsageMapper;
import com.bory.gad.site.service.ISiteService;
import com.bory.gad.site.service.SiteReferenceGuard;

/**
 * 公司地点库Service业务层处理
 * <p>
 * 树形结构用物化路径（node_path）维护，移动节点时由一条 UPDATE 批量重算
 * 当前节点与全部子孙的路径和层级；新增节点先插入拿自增 ID，再回填完整路径。
 * 每次写操作都追加一条 site_change_log（只增不改），快照为业务字段的 JSON。
 * 主要用途的变更会同步 site_usage 的 primary_guard 守卫，保证库层唯一性。
 * 删除与停用前经 {@link SiteReferenceGuard} 注册表检查业务引用（库存余额、生产单据），命中即阻断。
 * Excel 导入以地点编码为业务键：新增走 insertSite，覆盖更新走 updateSite + moveSiteNode，
 * 每一行单独开事务，单行失败只记录不阻断其余行。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class SiteServiceImpl implements ISiteService
{
    private static final Logger log = LoggerFactory.getLogger(SiteServiceImpl.class);
    /** 状态：启用 */
    private static final String STATUS_ENABLED = "ENABLED";

    /** 状态：停用 */
    private static final String STATUS_DISABLED = "DISABLED";

    /** 根节点路径 */
    private static final String ROOT_PATH = "/0/";

    /** 根节点ID */
    private static final long ROOT_ID = 0L;

    /** 默认同级排序号 */
    private static final int DEFAULT_SORT_ORDER = 10;

    /** 导入时未填写主要用途的默认值 */
    private static final String DEFAULT_USAGE = "GENERAL";

    /** 操作类型：新增 */
    private static final String OP_CREATE = "CREATE";

    /** 操作类型：修改 */
    private static final String OP_UPDATE = "UPDATE";

    /** 操作类型：树节点移动 */
    private static final String OP_MOVE = "MOVE";

    /** 操作类型：启用 */
    private static final String OP_ENABLE = "ENABLE";

    /** 操作类型：停用 */
    private static final String OP_DISABLE = "DISABLE";

    /** 操作类型：删除 */
    private static final String OP_DELETE = "DELETE";

    /** 操作类型：用途变更 */
    private static final String OP_USAGE_CHANGE = "USAGE_CHANGE";

    /**
     * 允许的业务用途编码。
     * 用途码带有跨模块语义（仓库/产线/设备等模块按码取数），
     * 属于行为约定而非纯展示配置，故在服务端白名单校验；
     * 字典 erp_site_usage 只负责前端展示文案。
     */
    private static final Set<String> USAGE_CODES = Set.copyOf(SiteV2Constants.USAGES);

    /** 导入时兼容的中文用途名称（与字典 erp_site_usage 的 label 保持一致） */
    private static final Map<String, String> USAGE_LABELS = SiteV2Constants.USAGE_LABELS;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private SiteUsageMapper siteUsageMapper;

    @Autowired
    private SiteChangeLogMapper siteChangeLogMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlatformTransactionManager transactionManager;

    /** 业务引用守卫（库存/生产模块实现，注册表化） */
    @Autowired(required = false)
    private List<SiteReferenceGuard> siteReferenceGuards = Collections.emptyList();

    @Override
    public List<SiteTreeVO> selectSiteTree(String keyword, String usageCode, String status,
                                           String domainCode, String locationType)
    {
        List<Site> allSites = siteMapper.selectList(new LambdaQueryWrapper<Site>()
                .orderByAsc(Site::getSortOrder)
                .orderByAsc(Site::getId));

        boolean hasFilter = StringUtils.isNotEmpty(keyword) || StringUtils.isNotEmpty(usageCode)
                || StringUtils.isNotEmpty(status) || StringUtils.isNotEmpty(domainCode)
                || StringUtils.isNotEmpty(locationType);
        Set<Long> matchedIds = null;
        if (hasFilter)
        {
            Set<Long> usageMatchedSiteIds = null;
            if (StringUtils.isNotEmpty(usageCode))
            {
                usageMatchedSiteIds = siteUsageMapper.selectList(new LambdaQueryWrapper<SiteUsage>()
                                .eq(SiteUsage::getUsageCode, usageCode)
                                .eq(SiteUsage::getStatus, STATUS_ENABLED))
                        .stream().map(SiteUsage::getSiteId).collect(Collectors.toSet());
            }

            String lowerKeyword = StringUtils.isEmpty(keyword) ? null : keyword.toLowerCase(Locale.ROOT);
            matchedIds = new HashSet<>();
            for (Site site : allSites)
            {
                boolean keywordOk = lowerKeyword == null
                        || site.getSiteCode().toLowerCase(Locale.ROOT).contains(lowerKeyword)
                        || site.getSiteName().toLowerCase(Locale.ROOT).contains(lowerKeyword);
                boolean statusOk = StringUtils.isEmpty(status) || status.equals(site.getStatus());
                boolean usageOk = usageMatchedSiteIds == null || usageMatchedSiteIds.contains(site.getId());
                boolean domainOk = StringUtils.isEmpty(domainCode) || domainCode.equals(site.getDomainCode());
                boolean typeOk = StringUtils.isEmpty(locationType) || locationType.equals(site.getLocationType());

                if (keywordOk && statusOk && usageOk && domainOk && typeOk)
                {
                    matchedIds.add(site.getId());
                    // 命中节点保留全部祖先，保证树路径完整
                    if (StringUtils.isNotEmpty(site.getNodePath()))
                    {
                        for (String segment : site.getNodePath().split("/"))
                        {
                            if (StringUtils.isNotEmpty(segment) && !"0".equals(segment))
                            {
                                matchedIds.add(Long.parseLong(segment));
                            }
                        }
                    }
                }
            }
        }

        final Set<Long> filterIds = matchedIds;
        List<Site> filtered = allSites.stream()
                .filter(site -> filterIds == null || filterIds.contains(site.getId()))
                .collect(Collectors.toList());
        return buildTree(filtered);
    }

    @Override
    public Map<String, Object> selectSiteMeta()
    {
        Map<String, Object> meta = new LinkedHashMap<>();
        List<Map<String, Object>> domains = new ArrayList<>();
        for (String domainCode : SiteV2Constants.DOMAINS)
        {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", domainCode);
            item.put("label", SiteV2Constants.DOMAIN_LABELS.get(domainCode));
            item.put("rootCode", SiteV2Constants.DOMAIN_ROOT_CODES.get(domainCode));
            item.put("allowedUsages", SiteV2Constants.DOMAIN_USAGES.get(domainCode));
            domains.add(item);
        }
        meta.put("domains", domains);

        List<Map<String, Object>> usages = new ArrayList<>();
        for (String usageCode : SiteV2Constants.USAGES)
        {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", usageCode);
            item.put("label", SiteV2Constants.USAGE_LABELS.get(usageCode));
            usages.add(item);
        }
        meta.put("usages", usages);

        List<Map<String, Object>> locationTypes = new ArrayList<>();
        for (String typeCode : SiteV2Constants.LOCATION_TYPES)
        {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", typeCode);
            item.put("label", SiteV2Constants.LOCATION_TYPE_LABELS.get(typeCode));
            locationTypes.add(item);
        }
        meta.put("locationTypes", locationTypes);
        meta.put("domainUsages", SiteV2Constants.DOMAIN_USAGES);
        meta.put("childTypes", SiteV2Constants.CHILD_TYPES);
        meta.put("systemRootUsage", SiteV2Constants.PRIMARY_USAGE_SYSTEM);
        return meta;
    }

    @Override
    public List<Map<String, Object>> selectDomainSummaries()
    {
        List<Site> allSites = siteMapper.selectList(new LambdaQueryWrapper<Site>()
                .orderByAsc(Site::getSortOrder)
                .orderByAsc(Site::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (String domainCode : SiteV2Constants.DOMAINS)
        {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("domainCode", domainCode);
            item.put("label", SiteV2Constants.DOMAIN_LABELS.get(domainCode));
            Site root = null;
            long total = 0;
            long enabled = 0;
            long disabled = 0;
            for (Site site : allSites)
            {
                if (SiteV2Constants.isSystemRoot(site) && domainCode.equals(site.getDomainCode()))
                {
                    root = site;
                }
                if (domainCode.equals(site.getDomainCode()))
                {
                    total++;
                    if (STATUS_ENABLED.equals(site.getStatus()))
                    {
                        enabled++;
                    }
                    else if (STATUS_DISABLED.equals(site.getStatus()))
                    {
                        disabled++;
                    }
                }
            }
            item.put("rootId", root == null ? null : String.valueOf(root.getId()));
            item.put("rootCode", root == null ? SiteV2Constants.DOMAIN_ROOT_CODES.get(domainCode) : root.getSiteCode());
            item.put("rootName", root == null ? null : root.getSiteName());
            item.put("totalCount", total);
            item.put("enabledCount", enabled);
            item.put("disabledCount", disabled);
            result.add(item);
        }
        return result;
    }

    @Override
    public SiteTreeVO selectSiteDetail(Long id)
    {
        Site site = requireSite(id);
        SiteTreeVO vo = new SiteTreeVO();
        BeanUtils.copyProperties(site, vo);
        vo.setUsages(selectSiteUsages(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertSite(SiteFormDTO dto)
    {
        validateUsageCode(dto.getPrimaryUsage());
        String status = StringUtils.isEmpty(dto.getStatus()) ? STATUS_ENABLED : dto.getStatus();
        validateStatus(status);
        String operator = currentOperator();

        boolean topLevel = dto.getParentId() == null || dto.getParentId() <= ROOT_ID;
        Site parent = null;
        String domainCode;
        String parentPath = ROOT_PATH;
        int parentLevel = 0;
        String locationType = normalizeLocationType(dto.getLocationType());
        if (topLevel)
        {
            domainCode = normalizeDomainCode(dto.getDomainCode());
            if (domainCode == null)
            {
                throw new ServiceException("新增顶级地点必须选择所属领域");
            }
            validateUsageForDomain(domainCode, dto.getPrimaryUsage());
            if (locationType == null)
            {
                throw new ServiceException("新增顶级地点必须选择物理类型");
            }
            if (!SiteV2Constants.isLocationType(locationType))
            {
                throw new ServiceException("地点物理类型不合法：" + dto.getLocationType());
            }
        }
        else
        {
            parent = requireSite(dto.getParentId());
            if (STATUS_DISABLED.equals(parent.getStatus()))
            {
                throw new ServiceException("父级地点已停用，禁止在其下新增子地点");
            }
            domainCode = parent.getDomainCode();
            validateUsageForDomain(domainCode, dto.getPrimaryUsage());
            if (locationType != null && !SiteV2Constants.isLocationType(locationType))
            {
                throw new ServiceException("地点物理类型不合法：" + dto.getLocationType());
            }
            if (!SiteV2Constants.childTypeAllowed(parent.getLocationType(), locationType))
            {
                throw new ServiceException("上级物理类型「" + parent.getLocationType() + "」不允许挂接子类型「"
                        + locationType + "」");
            }
            parentPath = parent.getNodePath();
            parentLevel = parent.getNodeLevel();
        }
        String qrContent = trimToNull(dto.getQrContent());
        if (qrContent != null && qrContent.length() > 32)
        {
            throw new ServiceException("二维码内容长度不能超过32个字符");
        }
        validateCoordinates(dto.getLongitude(), dto.getLatitude());

        // 编码留空自动生成（顶级分配 A-Z 字母，下级为「上级编码 + 两位序号」）；手工填写优先；编码删除后不再复用
        String siteCode = StringUtils.isEmpty(dto.getSiteCode())
                ? generateSiteCode(parent)
                : dto.getSiteCode().trim();
        if (siteMapper.countAnyByCode(siteCode) > 0)
        {
            throw new ServiceException("地点编码已存在（含已删除档案，编码不可复用）：" + siteCode);
        }

        Site site = new Site();
        site.setSiteCode(siteCode);
        site.setSiteName(dto.getSiteName().trim());
        site.setParentId(topLevel ? ROOT_ID : parent.getId());
        site.setNodePath(parentPath);
        site.setNodeLevel(parentLevel + 1);
        site.setSortOrder(dto.getSortOrder() == null ? DEFAULT_SORT_ORDER : dto.getSortOrder());
        site.setPrimaryUsage(dto.getPrimaryUsage());
        site.setDomainCode(domainCode);
        site.setLocationType(locationType);
        site.setIsSelectable(1);
        site.setQrContent(qrContent);
        site.setLongitude(dto.getLongitude());
        site.setLatitude(dto.getLatitude());
        site.setAddress(dto.getAddress());
        site.setManagerName(dto.getManagerName());
        site.setStatus(status);
        site.setRemark(dto.getRemark());
        site.setCreateBy(operator);
        site.setUpdateBy(operator);
        try
        {
            siteMapper.insert(site);
        }
        catch (DuplicateKeyException e)
        {
            // 预检与 insert 之间有并发窗口：兜住唯一索引冲突，不把 SQL 原文泄露给前端
            throw new ServiceException("地点编码已存在：" + siteCode);
        }

        // 物化路径依赖自增主键，插入拿到 ID 后回填
        site.setNodePath(parentPath + site.getId() + "/");
        siteMapper.updateById(site);

        // 初始化主要用途记录（主用途 primary_guard 固定 1）
        SiteUsage primaryUsage = new SiteUsage();
        primaryUsage.setSiteId(site.getId());
        primaryUsage.setUsageCode(site.getPrimaryUsage());
        primaryUsage.setIsPrimary(1);
        primaryUsage.setPrimaryGuard(1L);
        primaryUsage.setStatus(STATUS_ENABLED);
        primaryUsage.setCreateBy(operator);
        primaryUsage.setUpdateBy(operator);
        siteUsageMapper.insert(primaryUsage);

        appendLog(site, OP_CREATE, null, toJson(siteSnapshot(site)), "新增地点档案", operator);
        return site.getId();
    }

    /**
     * 自动生成地点编码：顶级节点分配 A-Z 字母（跳过已占用/已删除编码），
     * 下级为「上级编码 + 两位序号」；编码删除后不再复用。
     * 同一上级下并发建档时锁父行串行化取号。
     */
    private String generateSiteCode(Site parent)
    {
        if (parent == null)
        {
            for (char letter = 'A'; letter <= 'Z'; letter++)
            {
                String candidate = String.valueOf(letter);
                if (siteMapper.countAnyByCode(candidate) == 0)
                {
                    return candidate;
                }
            }
            throw new ServiceException("顶级地点编码 A-Z 已全部使用，请手工指定地点编码");
        }

        // 锁父行：同一上级下的并发新增串行取号，避免生成重复序号
        siteMapper.selectOne(new LambdaQueryWrapper<Site>()
                .eq(Site::getId, parent.getId())
                .last("FOR UPDATE"));

        String prefix = parent.getSiteCode();
        int maxSeq = 0;
        List<String> childCodes = siteMapper.selectAllChildCodes(parent.getId());
        for (String childCode : childCodes == null ? Collections.<String>emptyList() : childCodes)
        {
            if (childCode == null || childCode.length() != prefix.length() + 2
                    || !childCode.startsWith(prefix))
            {
                continue;
            }
            String suffix = childCode.substring(prefix.length());
            if (suffix.matches("\\d{2}"))
            {
                maxSeq = Math.max(maxSeq, Integer.parseInt(suffix));
            }
        }
        if (maxSeq >= 99)
        {
            throw new ServiceException("上级地点「" + parent.getSiteName()
                    + "」下的两位序号已用完，请手工指定地点编码");
        }
        String candidate = prefix + String.format("%02d", maxSeq + 1);
        while (siteMapper.countAnyByCode(candidate) > 0)
        {
            maxSeq++;
            if (maxSeq >= 99)
            {
                throw new ServiceException("上级地点「" + parent.getSiteName()
                        + "」下的两位序号已用完，请手工指定地点编码");
            }
            candidate = prefix + String.format("%02d", maxSeq + 1);
        }
        return candidate;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSite(Long id, SiteFormDTO dto)
    {
        Site existing = requireSite(id);
        boolean systemRoot = SiteV2Constants.isSystemRoot(existing);
        if (systemRoot)
        {
            validateSystemRootUpdate(existing, dto);
        }
        else
        {
            validateUsageCode(dto.getPrimaryUsage());
            validateUsageForDomain(existing.getDomainCode(), dto.getPrimaryUsage());
        }
        String targetStatus = StringUtils.isEmpty(dto.getStatus()) ? existing.getStatus() : dto.getStatus();
        validateStatus(targetStatus);
        if (systemRoot && !Objects.equals(targetStatus, existing.getStatus()))
        {
            throw new ServiceException("系统顶级领域根不允许启停：" + existing.getSiteCode());
        }
        if (STATUS_DISABLED.equals(targetStatus) && !STATUS_DISABLED.equals(existing.getStatus()))
        {
            assertNoBusinessReference(id, "停用");
        }
        String operator = currentOperator();
        String beforeJson = toJson(siteSnapshot(existing));
        validateCoordinates(dto.getLongitude(), dto.getLatitude());

        String newLocationType = trimToNull(dto.getLocationType());
        if (newLocationType != null)
        {
            newLocationType = newLocationType.toUpperCase(Locale.ROOT);
            if (!SiteV2Constants.isLocationType(newLocationType))
            {
                throw new ServiceException("地点物理类型不合法：" + dto.getLocationType());
            }
        }
        else
        {
            newLocationType = existing.getLocationType();
        }
        if (!Objects.equals(newLocationType, existing.getLocationType()))
        {
            Site parent = existing.getParentId() != null && existing.getParentId() > ROOT_ID
                    ? requireSite(existing.getParentId()) : null;
            if (parent != null && !SiteV2Constants.childTypeAllowed(parent.getLocationType(), newLocationType))
            {
                throw new ServiceException("上级物理类型「" + parent.getLocationType() + "」不允许挂接子类型「"
                        + newLocationType + "」");
            }
            List<Site> children = siteMapper.selectList(new LambdaQueryWrapper<Site>()
                    .eq(Site::getParentId, existing.getId()));
            for (Site child : children)
            {
                if (!SiteV2Constants.childTypeAllowed(newLocationType, child.getLocationType()))
                {
                    throw new ServiceException("存在下级节点「" + child.getSiteCode() + " - " + child.getSiteName()
                            + "」（类型 " + child.getLocationType() + "）与当前物理类型「" + newLocationType
                            + "」不兼容，请先调整下级类型");
                }
            }
        }
        String qrContent = trimToNull(dto.getQrContent());
        if (qrContent != null && qrContent.length() > 32)
        {
            throw new ServiceException("二维码内容长度不能超过32个字符");
        }
        if (qrContent != null && Integer.valueOf(0).equals(existing.getIsSelectable()))
        {
            throw new ServiceException("系统顶级领域根不允许填写二维码内容");
        }

        // 编码不可变更：忽略入参中的 siteCode；所属领域由顶级根决定，不可在此修改
        existing.setSiteName(dto.getSiteName().trim());
        existing.setSortOrder(dto.getSortOrder() == null ? existing.getSortOrder() : dto.getSortOrder());
        existing.setLocationType(newLocationType);
        existing.setQrContent(qrContent);
        existing.setLongitude(dto.getLongitude());
        existing.setLatitude(dto.getLatitude());
        existing.setAddress(dto.getAddress());
        existing.setManagerName(dto.getManagerName());
        existing.setRemark(dto.getRemark());
        existing.setUpdateBy(operator);

        if (!Objects.equals(existing.getPrimaryUsage(), dto.getPrimaryUsage()))
        {
            existing.setPrimaryUsage(dto.getPrimaryUsage());
            // 用途子表做主用途迁移，内部会追加 USAGE_CHANGE 日志
            syncPrimaryUsageRecord(existing, dto.getPrimaryUsage());
        }

        siteMapper.updateById(existing);
        appendLog(existing, OP_UPDATE, beforeJson, toJson(siteSnapshot(existing)), "编辑地点属性", operator);

        if (!Objects.equals(existing.getStatus(), targetStatus))
        {
            String statusBeforeJson = toJson(siteSnapshot(existing));
            applyStatusChange(existing, targetStatus, operator);
            appendLog(existing, STATUS_ENABLED.equals(targetStatus) ? OP_ENABLE : OP_DISABLE,
                    statusBeforeJson, toJson(siteSnapshot(existing)), "编辑地点时变更状态", operator);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveSiteNode(SiteMoveDTO dto)
    {
        Site node = requireSite(dto.getSiteId());
        assertNotSystemRoot(node, "移动");
        Long targetParentId = dto.getTargetParentId() == null ? ROOT_ID : dto.getTargetParentId();
        String operator = currentOperator();

        if (targetParentId <= ROOT_ID)
        {
            throw new ServiceException("地点 V2 不允许移动为顶级节点，请选择具体领域内的目标上级");
        }
        if (Objects.equals(node.getId(), targetParentId))
        {
            throw new ServiceException("禁止将地点移动到自身节点下");
        }
        if (Objects.equals(node.getParentId(), targetParentId))
        {
            throw new ServiceException("目标上级节点未发生变化");
        }

        Site targetParent = requireSite(targetParentId);
        if (StringUtils.isNotEmpty(targetParent.getNodePath())
                && targetParent.getNodePath().startsWith(node.getNodePath()))
        {
            throw new ServiceException("禁止将地点移动到自身的子孙节点下");
        }
        if (STATUS_DISABLED.equals(targetParent.getStatus()))
        {
            throw new ServiceException("目标上级地点处于停用状态，不允许移入");
        }
        // 领域只能从顶级根继承，禁止跨领域搬家；同一领域内移动时类型必须与目标上级兼容
        if (StringUtils.isNotEmpty(node.getDomainCode()) && StringUtils.isNotEmpty(targetParent.getDomainCode())
                && !node.getDomainCode().equals(targetParent.getDomainCode()))
        {
            throw new ServiceException("禁止跨顶级领域移动地点节点（当前领域 " + node.getDomainCode()
                    + "，目标上级领域 " + targetParent.getDomainCode() + "）");
        }
        if (!SiteV2Constants.childTypeAllowed(targetParent.getLocationType(), node.getLocationType()))
        {
            throw new ServiceException("目标上级物理类型「" + targetParent.getLocationType()
                    + "」不允许挂接子类型「" + node.getLocationType() + "」");
        }
        String newParentPath = targetParent.getNodePath();
        int newParentLevel = targetParent.getNodeLevel();

        String beforeJson = toJson(siteSnapshot(node));
        String oldPrefix = node.getNodePath();
        String newPrefix = newParentPath + node.getId() + "/";
        int levelDelta = (newParentLevel + 1) - node.getNodeLevel();

        node.setParentId(targetParentId);
        if (dto.getSortOrder() != null)
        {
            node.setSortOrder(dto.getSortOrder());
        }
        node.setUpdateBy(operator);
        if (node.getDomainCode() == null && targetParent.getDomainCode() != null)
        {
            node.setDomainCode(targetParent.getDomainCode());
            siteMapper.updateDescendantDomains(oldPrefix, targetParent.getDomainCode());
        }
        siteMapper.updateById(node);

        // 当前节点和全部子孙的物化路径、层级一次重算
        siteMapper.updateDescendantPaths(oldPrefix, newPrefix, levelDelta);

        Site afterNode = requireSite(node.getId());
        appendLog(node, OP_MOVE, beforeJson, toJson(siteSnapshot(afterNode)),
                StringUtils.isNotEmpty(dto.getReason()) ? dto.getReason() : "地点树节点移动", operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeSiteStatus(Long id, String status, String reason)
    {
        Site site = requireSite(id);
        assertNotSystemRoot(site, "启停");
        validateStatus(status);
        if (Objects.equals(site.getStatus(), status))
        {
            return;
        }
        if (STATUS_DISABLED.equals(status))
        {
            assertNoBusinessReference(id, "停用");
        }

        String operator = currentOperator();
        String beforeJson = toJson(siteSnapshot(site));
        applyStatusChange(site, status, operator);
        appendLog(site, STATUS_ENABLED.equals(status) ? OP_ENABLE : OP_DISABLE, beforeJson,
                toJson(siteSnapshot(site)), StringUtils.isNotEmpty(reason) ? reason : null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSite(Long id, String reason)
    {
        Site site = requireSite(id);
        assertNotSystemRoot(site, "删除");
        long childCount = siteMapper.selectCount(new LambdaQueryWrapper<Site>()
                .eq(Site::getParentId, id));
        if (childCount > 0)
        {
            throw new ServiceException("当前地点下存在下级地点，禁止直接删除");
        }
        assertNoBusinessReference(id, "删除");

        String operator = currentOperator();
        String beforeJson = toJson(siteSnapshot(site));
        siteUsageMapper.softDeleteBySiteId(id, operator);
        siteMapper.softDeleteById(id, operator);

        appendLog(site, OP_DELETE, beforeJson, null,
                StringUtils.isNotEmpty(reason) ? reason : "删除地点档案", operator);
    }

    @Override
    public List<SiteUsage> selectSiteUsages(Long siteId)
    {
        return siteUsageMapper.selectList(new LambdaQueryWrapper<SiteUsage>()
                .eq(SiteUsage::getSiteId, siteId)
                .orderByDesc(SiteUsage::getIsPrimary)
                .orderByAsc(SiteUsage::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveSiteUsages(Long siteId, List<SiteUsageDTO> usages)
    {
        Site site = requireSite(siteId);
        assertNotSystemRoot(site, "配置用途");
        if (usages == null || usages.isEmpty())
        {
            throw new ServiceException("至少需要保留一个主要用途");
        }

        long primaryCount = usages.stream().filter(usage -> Objects.equals(usage.getIsPrimary(), 1)).count();
        if (primaryCount != 1)
        {
            throw new ServiceException("每个地点必须且只能设置一个主要用途");
        }

        Set<String> usageCodes = new HashSet<>();
        for (SiteUsageDTO dto : usages)
        {
            validateUsageForDomain(site.getDomainCode(), dto.getUsageCode());
            if (!usageCodes.add(dto.getUsageCode()))
            {
                throw new ServiceException("存在重复的用途配置：" + dto.getUsageCode());
            }
        }

        String operator = currentOperator();
        String beforeJson = toJson(usageSnapshot(selectSiteUsages(siteId)));
        siteUsageMapper.softDeleteBySiteId(siteId, operator);

        String newPrimaryUsage = site.getPrimaryUsage();
        long guardSeq = System.currentTimeMillis() * 100;
        for (SiteUsageDTO dto : usages)
        {
            SiteUsage entity = new SiteUsage();
            entity.setSiteId(siteId);
            entity.setUsageCode(dto.getUsageCode());
            entity.setIsPrimary(dto.getIsPrimary());
            // 主用途固定 primary_guard=1，非主用途取递增正整数，绕开唯一索引限制
            entity.setPrimaryGuard(Objects.equals(dto.getIsPrimary(), 1) ? 1L : ++guardSeq);
            entity.setStatus(Objects.equals(dto.getIsPrimary(), 1) ? STATUS_ENABLED
                    : (StringUtils.isEmpty(dto.getStatus()) ? STATUS_ENABLED : dto.getStatus()));
            entity.setRemark(dto.getRemark());
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            siteUsageMapper.insert(entity);

            if (Objects.equals(dto.getIsPrimary(), 1))
            {
                newPrimaryUsage = dto.getUsageCode();
            }
        }

        if (!Objects.equals(site.getPrimaryUsage(), newPrimaryUsage))
        {
            site.setPrimaryUsage(newPrimaryUsage);
            site.setUpdateBy(operator);
            siteMapper.updateById(site);
        }

        appendLog(site, OP_USAGE_CHANGE, beforeJson, toJson(usageSnapshot(selectSiteUsages(siteId))),
                "更新地点多用途配置", operator);
    }

    @Override
    public IPage<SiteChangeLog> selectSiteChangeLogs(Long siteId, Page<SiteChangeLog> page)
    {
        return siteChangeLogMapper.selectLogPage(page, new LambdaQueryWrapper<SiteChangeLog>()
                .eq(SiteChangeLog::getSiteId, siteId)
                .orderByDesc(SiteChangeLog::getOperateTime)
                .orderByDesc(SiteChangeLog::getId));
    }

    @Override
    public List<SiteTreeVO> selectSelectableSites(String usageCode, Boolean onlyEnabled, String keyword, Long parentId,
                                                  String domainCode, List<String> locationTypes, Boolean excludeRoots)
    {
        String statusFilter = Boolean.FALSE.equals(onlyEnabled) ? null : STATUS_ENABLED;
        List<SiteTreeVO> tree = selectSiteTree(keyword, usageCode, statusFilter, domainCode, null);
        if (locationTypes != null && !locationTypes.isEmpty())
        {
            tree = filterByLocationTypes(tree, locationTypes);
        }
        if (parentId != null && parentId > ROOT_ID)
        {
            tree = findSubTree(tree, parentId);
        }
        if (!Boolean.FALSE.equals(excludeRoots))
        {
            tree = stripNonSelectable(tree);
        }
        return tree;
    }

    @Override
    public SiteTreeVO selectSelectableSite(Long id)
    {
        Site site = requireSite(id);
        SiteTreeVO vo = new SiteTreeVO();
        BeanUtils.copyProperties(site, vo);
        return vo;
    }

    @Override
    public List<SiteReferenceItem> selectSiteReferences(Long siteId)
    {
        requireSite(siteId);
        List<SiteReferenceItem> result = new ArrayList<>();
        for (SiteReferenceGuard guard : siteReferenceGuards)
        {
            try
            {
                List<SiteReferenceItem> items = guard.references(siteId);
                if (items != null)
                {
                    result.addAll(items);
                }
            }
            catch (Exception e)
            {
                log.warn("地点引用明细查询失败: siteId={}, guard={}", siteId, guard.getClass().getName(), e);
            }
            try
            {
                String reason = guard.blockingReason(siteId);
                if (StringUtils.isNotEmpty(reason) && result.stream().noneMatch(item -> reason.equals(item.getLabel())))
                {
                    result.add(new SiteReferenceItem("业务模块", "-", reason, 1, reason));
                }
            }
            catch (Exception e)
            {
                log.warn("地点引用阻断检查失败: siteId={}, guard={}", siteId, guard.getClass().getName(), e);
            }
        }
        return result;
    }

    @Override
    public List<SiteExcelVO> selectSiteExportList(String keyword, String usageCode, String status,
                                                  String domainCode, String locationType)
    {
        List<Site> allSites = siteMapper.selectList(new LambdaQueryWrapper<Site>()
                .orderByAsc(Site::getSortOrder)
                .orderByAsc(Site::getId));
        Map<Long, Site> siteById = new HashMap<>();
        for (Site site : allSites)
        {
            siteById.put(site.getId(), site);
        }

        // 用途过滤与树接口同口径：只看启用中的用途配置
        Set<Long> usageMatchedSiteIds = null;
        if (StringUtils.isNotEmpty(usageCode))
        {
            usageMatchedSiteIds = siteUsageMapper.selectList(new LambdaQueryWrapper<SiteUsage>()
                            .eq(SiteUsage::getUsageCode, usageCode)
                            .eq(SiteUsage::getStatus, STATUS_ENABLED))
                    .stream().map(SiteUsage::getSiteId).collect(Collectors.toSet());
        }

        String lowerKeyword = StringUtils.isEmpty(keyword) ? null : keyword.trim().toLowerCase(Locale.ROOT);
        Set<Long> matchedIds = new HashSet<>();
        for (Site site : allSites)
        {
            boolean keywordOk = lowerKeyword == null
                    || site.getSiteCode().toLowerCase(Locale.ROOT).contains(lowerKeyword)
                    || site.getSiteName().toLowerCase(Locale.ROOT).contains(lowerKeyword);
            boolean statusOk = StringUtils.isEmpty(status) || status.equals(site.getStatus());
            boolean usageOk = usageMatchedSiteIds == null || usageMatchedSiteIds.contains(site.getId());
            boolean domainOk = StringUtils.isEmpty(domainCode) || domainCode.equals(site.getDomainCode());
            boolean typeOk = StringUtils.isEmpty(locationType) || locationType.equals(site.getLocationType());
            if (keywordOk && statusOk && usageOk && domainOk && typeOk)
            {
                matchedIds.add(site.getId());
            }
        }

        Map<Long, List<Site>> childrenByParent = new HashMap<>();
        for (Site site : allSites)
        {
            Long parentId = site.getParentId() == null ? ROOT_ID : site.getParentId();
            childrenByParent.computeIfAbsent(parentId, key -> new ArrayList<>()).add(site);
        }
        List<SiteExcelVO> result = new ArrayList<>();
        appendExportRows(ROOT_ID, childrenByParent, siteById, matchedIds, result);
        return result;
    }

    @Override
    public String importSite(List<SiteExcelVO> list, boolean updateSupport)
    {
        if (list == null || list.isEmpty())
        {
            throw new ServiceException("导入数据为空，请填写 Excel 后重试");
        }
        for (SiteExcelVO row : list)
        {
            if (row == null)
            {
                throw new ServiceException("Excel 表头与导入模板不一致，请下载最新模板后重新填写");
            }
        }

        Map<String, Site> siteByCode = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Site site : siteMapper.selectList(new LambdaQueryWrapper<>()))
        {
            siteByCode.put(site.getSiteCode(), site);
        }

        List<ImportRow> pending = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        // 库表编码比对不区分大小写（与 utf8mb4 默认排序规则一致），文件内重复也用同一口径
        Map<String, Integer> firstRowByCode = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        // counters[0] 新增，counters[1] 更新
        int[] counters = new int[2];
        for (int i = 0; i < list.size(); i++)
        {
            SiteExcelVO data = list.get(i);
            int rowNo = i + 2;
            String code = trimToNull(data.getSiteCode());
            if (code == null)
            {
                failures.add("第" + rowNo + "行：地点编码不能为空");
                continue;
            }
            Integer firstRow = firstRowByCode.putIfAbsent(code, rowNo);
            if (firstRow != null)
            {
                failures.add("第" + rowNo + "行[" + code + "]：与第" + firstRow + "行地点编码重复");
                continue;
            }
            pending.add(new ImportRow(rowNo, code, data));
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        // 多轮重试：文件内上级行可能排在子行之后，父级就绪后再处理下一批
        boolean progressed = true;
        while (!pending.isEmpty() && progressed)
        {
            progressed = false;
            Iterator<ImportRow> iterator = pending.iterator();
            while (iterator.hasNext())
            {
                ImportRow row = iterator.next();
                String parentCode = trimToNull(row.data.getParentCode());
                Long parentId = ROOT_ID;
                if (parentCode != null)
                {
                    if (parentCode.equals(row.code))
                    {
                        failures.add("第" + row.rowNo + "行[" + row.code + "]：上级编码不能是自身");
                        iterator.remove();
                        progressed = true;
                        continue;
                    }
                    Site parent = siteByCode.get(parentCode);
                    if (parent == null)
                    {
                        // 可能是排在后面的上级行，留给下一轮
                        continue;
                    }
                    parentId = parent.getId();
                }
                final Long targetParentId = parentId;
                final boolean parentSpecified = parentCode != null;
                try
                {
                    transactionTemplate.executeWithoutResult(status -> importRow(
                            row, targetParentId, parentSpecified, updateSupport, siteByCode, counters));
                }
                catch (Exception e)
                {
                    log.warn("地点导入第 {} 行处理失败: code={}", row.rowNo, row.code, e);
                    failures.add("第" + row.rowNo + "行[" + row.code + "]：" + importErrorMessage(e));
                }
                iterator.remove();
                progressed = true;
            }
        }
        for (ImportRow row : pending)
        {
            failures.add("第" + row.rowNo + "行[" + row.code + "]：上级编码 "
                    + trimToNull(row.data.getParentCode()) + " 不存在或与导入数据形成循环引用");
        }
        return buildImportMessage(counters, failures);
    }

    /**
     * 处理单行导入：编码不存在时新增；已存在且允许覆盖时先调上级再改属性。
     * 由 TransactionTemplate 包裹，单行内多次写操作要么全生效要么全回滚。
     */
    private void importRow(ImportRow row, Long parentId, boolean parentSpecified, boolean updateSupport,
                           Map<String, Site> siteByCode, int[] counters)
    {
        SiteExcelVO data = row.data;
        String name = trimToNull(data.getSiteName());
        if (name == null)
        {
            throw new ServiceException("地点名称不能为空");
        }
        if (name.length() > 120)
        {
            throw new ServiceException("地点名称长度不能超过120个字符");
        }
        String address = trimToNull(data.getAddress());
        if (address != null && address.length() > 255)
        {
            throw new ServiceException("物理位置长度不能超过255个字符");
        }
        String managerName = trimToNull(data.getManagerName());
        if (managerName != null && managerName.length() > 64)
        {
            throw new ServiceException("负责人长度不能超过64个字符");
        }
        String remark = trimToNull(data.getRemark());
        if (remark != null && remark.length() > 500)
        {
            throw new ServiceException("备注长度不能超过500个字符");
        }
        String usageCode = normalizeUsageCode(data.getPrimaryUsage());
        String status = normalizeStatus(data.getStatus());
        String domainCode = normalizeDomainCode(data.getDomainCode());
        String locationType = normalizeLocationType(data.getLocationType());
        if (locationType != null && !SiteV2Constants.isLocationType(locationType))
        {
            throw new ServiceException("地点物理类型不合法：" + data.getLocationType());
        }
        String qrContent = trimToNull(data.getQrContent());
        if (qrContent != null && qrContent.length() > 32)
        {
            throw new ServiceException("二维码内容长度不能超过32个字符");
        }

        Site existing = siteByCode.get(row.code);
        if (existing == null)
        {
            Site parent = requireSite(parentId);
            String expectedDomain = parent.getDomainCode();
            if (domainCode != null && expectedDomain != null && !domainCode.equals(expectedDomain))
            {
                throw new ServiceException("所属领域 " + domainCode + " 与上级地点所属领域 " + expectedDomain + " 不一致");
            }
            String effectiveUsage = usageCode == null ? DEFAULT_USAGE : usageCode;
            SiteFormDTO dto = new SiteFormDTO();
            dto.setSiteCode(row.code);
            dto.setSiteName(name);
            dto.setParentId(parentId);
            dto.setPrimaryUsage(effectiveUsage);
            dto.setStatus(status == null ? STATUS_ENABLED : status);
            dto.setSortOrder(data.getSortOrder());
            dto.setLocationType(locationType == null
                    ? SiteV2Constants.legacyUsageToType(effectiveUsage) : locationType);
            dto.setQrContent(qrContent);
            dto.setLongitude(data.getLongitude());
            dto.setLatitude(data.getLatitude());
            dto.setAddress(address);
            dto.setManagerName(managerName);
            dto.setRemark(remark);
            Long id = insertSite(dto);
            siteByCode.put(row.code, requireSite(id));
            counters[0]++;
            return;
        }

        if (!updateSupport)
        {
            throw new ServiceException("地点编码已存在（如需覆盖更新请勾选对应选项）");
        }
        if (domainCode != null && existing.getDomainCode() != null
                && !domainCode.equals(existing.getDomainCode()))
        {
            throw new ServiceException("所属领域由顶级领域根继承，不能通过导入修改（当前 "
                    + existing.getDomainCode() + "，导入 " + domainCode + "）");
        }
        if (parentSpecified && !Objects.equals(existing.getParentId(), parentId))
        {
            SiteMoveDTO moveDTO = new SiteMoveDTO();
            moveDTO.setSiteId(existing.getId());
            moveDTO.setTargetParentId(parentId);
            moveDTO.setReason("Excel 导入调整上级地点");
            moveSiteNode(moveDTO);
        }
        SiteFormDTO dto = new SiteFormDTO();
        dto.setSiteCode(row.code);
        dto.setSiteName(name);
        dto.setPrimaryUsage(usageCode == null ? existing.getPrimaryUsage() : usageCode);
        dto.setStatus(status);
        dto.setSortOrder(data.getSortOrder());
        dto.setLocationType(locationType == null ? existing.getLocationType() : locationType);
        dto.setQrContent(qrContent);
        dto.setLongitude(data.getLongitude());
        dto.setLatitude(data.getLatitude());
        dto.setAddress(address);
        dto.setManagerName(managerName);
        dto.setRemark(remark);
        updateSite(existing.getId(), dto);
        counters[1]++;
    }

    /**
     * 主用途变更时同步用途子表：把现有记录整体改写成目标主用途对应的配置。
     */
    private void syncPrimaryUsageRecord(Site site, String newPrimaryUsageCode)
    {
        List<SiteUsage> currentList = selectSiteUsages(site.getId());
        List<SiteUsageDTO> dtoList = new ArrayList<>();
        boolean matched = false;
        for (SiteUsage usage : currentList)
        {
            SiteUsageDTO dto = new SiteUsageDTO();
            dto.setUsageCode(usage.getUsageCode());
            dto.setStatus(usage.getStatus());
            dto.setRemark(usage.getRemark());
            if (Objects.equals(usage.getUsageCode(), newPrimaryUsageCode))
            {
                dto.setIsPrimary(1);
                dto.setStatus(STATUS_ENABLED);
                matched = true;
            }
            else
            {
                dto.setIsPrimary(0);
            }
            dtoList.add(dto);
        }
        if (!matched)
        {
            SiteUsageDTO added = new SiteUsageDTO();
            added.setUsageCode(newPrimaryUsageCode);
            added.setIsPrimary(1);
            added.setStatus(STATUS_ENABLED);
            dtoList.add(0, added);
        }
        saveSiteUsages(site.getId(), dtoList);
    }

    /**
     * 启停守卫：停用要求无启用中的下级；启用要求上级处于启用状态。
     */
    private void applyStatusChange(Site site, String status, String operator)
    {
        if (STATUS_DISABLED.equals(status))
        {
            long activeChildren = siteMapper.selectCount(new LambdaQueryWrapper<Site>()
                    .eq(Site::getParentId, site.getId())
                    .eq(Site::getStatus, STATUS_ENABLED));
            if (activeChildren > 0)
            {
                throw new ServiceException("当前地点下仍存在 " + activeChildren + " 个启用中的下级地点，请先停用下级节点");
            }
        }
        else if (site.getParentId() != null && site.getParentId() > ROOT_ID)
        {
            Site parent = requireSite(site.getParentId());
            if (STATUS_DISABLED.equals(parent.getStatus()))
            {
                throw new ServiceException("上级地点处于停用状态，请先启用上级地点");
            }
        }

        site.setStatus(status);
        site.setUpdateBy(operator);
        siteMapper.updateById(site);
    }

    /** 组装树：不在结果集中的父节点不会凭空造节点，命中节点由调用方保证祖先完整 */
    private List<SiteTreeVO> buildTree(List<Site> sites)
    {
        Map<Long, List<SiteTreeVO>> childrenByParent = new HashMap<>();
        List<SiteTreeVO> allNodes = new ArrayList<>();
        for (Site site : sites)
        {
            SiteTreeVO vo = new SiteTreeVO();
            BeanUtils.copyProperties(site, vo);
            allNodes.add(vo);
            Long parentId = site.getParentId() == null ? ROOT_ID : site.getParentId();
            childrenByParent.computeIfAbsent(parentId, key -> new ArrayList<>()).add(vo);
        }
        for (SiteTreeVO vo : allNodes)
        {
            vo.setChildren(childrenByParent.getOrDefault(vo.getId(), Collections.emptyList()));
        }
        return childrenByParent.getOrDefault(ROOT_ID, Collections.emptyList());
    }

    /** 在树中定位节点并返回其子树（地点选择器按 parentId 下钻时使用） */
    private List<SiteTreeVO> findSubTree(List<SiteTreeVO> nodes, Long targetId)
    {
        for (SiteTreeVO node : nodes)
        {
            if (Objects.equals(node.getId(), targetId))
            {
                return node.getChildren();
            }
            List<SiteTreeVO> found = findSubTree(node.getChildren(), targetId);
            if (!found.isEmpty())
            {
                return found;
            }
        }
        return Collections.emptyList();
    }

    /** 树先序遍历导出列表：父节点先于子节点，便于人工校对与重新导入 */
    private void appendExportRows(Long parentId, Map<Long, List<Site>> childrenByParent, Map<Long, Site> siteById,
                                  Set<Long> matchedIds, List<SiteExcelVO> result)
    {
        for (Site site : childrenByParent.getOrDefault(parentId, Collections.emptyList()))
        {
            if (matchedIds.contains(site.getId()))
            {
                result.add(toExcelRow(site, siteById));
            }
            appendExportRows(site.getId(), childrenByParent, siteById, matchedIds, result);
        }
    }

    private SiteExcelVO toExcelRow(Site site, Map<Long, Site> siteById)
    {
        SiteExcelVO row = new SiteExcelVO();
        row.setSiteCode(site.getSiteCode());
        row.setSiteName(site.getSiteName());
        Site parent = site.getParentId() == null || site.getParentId() <= ROOT_ID
                ? null : siteById.get(site.getParentId());
        row.setParentCode(parent == null ? null : parent.getSiteCode());
        row.setDomainCode(site.getDomainCode());
        row.setLocationType(site.getLocationType());
        row.setPrimaryUsage(site.getPrimaryUsage());
        row.setStatus(site.getStatus());
        row.setSortOrder(site.getSortOrder());
        row.setAddress(site.getAddress());
        row.setManagerName(site.getManagerName());
        row.setQrContent(site.getQrContent());
        row.setLongitude(site.getLongitude());
        row.setLatitude(site.getLatitude());
        row.setRemark(site.getRemark());
        return row;
    }

    /** 导入时用途兼容业务码与中文名称（字典 erp_site_usage 的展示文案） */
    private String normalizeUsageCode(String raw)
    {
        String value = trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        String code = value.toUpperCase(Locale.ROOT);
        if (USAGE_CODES.contains(code))
        {
            return code;
        }
        for (Map.Entry<String, String> entry : USAGE_LABELS.entrySet())
        {
            if (entry.getValue().equals(value))
            {
                return entry.getKey();
            }
        }
        throw new ServiceException("地点用途不合法：" + value
                + "（可选 " + String.join("/", SiteV2Constants.USAGES) + "）");
    }

    private String normalizeDomainCode(String raw)
    {
        String value = trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        String code = value.toUpperCase(Locale.ROOT);
        if (SiteV2Constants.DOMAIN_LABELS.containsKey(code))
        {
            return code;
        }
        for (Map.Entry<String, String> entry : SiteV2Constants.DOMAIN_LABELS.entrySet())
        {
            if (entry.getValue().equals(value))
            {
                return entry.getKey();
            }
        }
        throw new ServiceException("所属领域不合法：" + value + "（可选 "
                + String.join("/", SiteV2Constants.DOMAINS) + "）");
    }

    private String domainUsageMessage(String domainCode, String usageCode)
    {
        String domainLabel = domainCode == null ? ""
                : SiteV2Constants.DOMAIN_LABELS.getOrDefault(domainCode, domainCode);
        String usageLabel = SiteV2Constants.USAGE_LABELS.getOrDefault(usageCode, usageCode);
        return "领域「" + domainLabel + "」不允许用途「" + usageLabel + "」（" + usageCode + "）";
    }

    private void validateUsageForDomain(String domainCode, String usageCode)
    {
        validateUsageCode(usageCode);
        if (StringUtils.isNotEmpty(domainCode) && !SiteV2Constants.usageAllowed(domainCode, usageCode))
        {
            throw new ServiceException(domainUsageMessage(domainCode, usageCode));
        }
    }

    private String normalizeLocationType(String raw)
    {
        String value = trimToNull(raw);
        return value == null ? null : value.toUpperCase(Locale.ROOT);
    }

    private void validateCoordinates(BigDecimal longitude, BigDecimal latitude)
    {
        if (longitude == null && latitude == null)
        {
            return;
        }
        if (longitude == null || latitude == null)
        {
            throw new ServiceException("经度和纬度必须同时填写或同时留空");
        }
        if (longitude.compareTo(new BigDecimal("-180")) < 0 || longitude.compareTo(new BigDecimal("180")) > 0)
        {
            throw new ServiceException("经度必须在 -180 到 180 之间");
        }
        if (latitude.compareTo(new BigDecimal("-90")) < 0 || latitude.compareTo(new BigDecimal("90")) > 0)
        {
            throw new ServiceException("纬度必须在 -90 到 90 之间");
        }
    }

    /** 系统根仅允许维护基础信息；编码、上级层级、领域、主用途、物理类型、启停、二维码均受保护 */
    private void validateSystemRootUpdate(Site existing, SiteFormDTO dto)
    {
        if (!SiteV2Constants.PRIMARY_USAGE_SYSTEM.equals(dto.getPrimaryUsage()))
        {
            throw new ServiceException("系统顶级领域根主要用途固定为 SYSTEM，不允许修改：" + existing.getSiteCode());
        }
        String requestedType = normalizeLocationType(dto.getLocationType());
        if (requestedType != null && !Objects.equals(requestedType, existing.getLocationType()))
        {
            throw new ServiceException("系统顶级领域根不允许修改物理类型：" + existing.getSiteCode());
        }
        if (dto.getParentId() != null && !Objects.equals(dto.getParentId(), existing.getParentId()))
        {
            throw new ServiceException("系统顶级领域根不允许修改上级层级：" + existing.getSiteCode());
        }
        if (StringUtils.isNotEmpty(trimToNull(dto.getSiteCode()))
                && !Objects.equals(dto.getSiteCode().trim(), existing.getSiteCode()))
        {
            throw new ServiceException("系统顶级领域根不允许修改地点编码：" + existing.getSiteCode());
        }
    }

    private void assertNotSystemRoot(Site site, String action)
    {
        if (SiteV2Constants.isSystemRoot(site))
        {
            throw new ServiceException("系统顶级领域根不允许" + action + "：" + site.getSiteCode());
        }
    }

    private List<SiteTreeVO> filterByLocationTypes(List<SiteTreeVO> nodes, List<String> locationTypes)
    {
        List<SiteTreeVO> result = new ArrayList<>();
        for (SiteTreeVO node : nodes)
        {
            List<SiteTreeVO> filteredChildren = filterByLocationTypes(node.getChildren(), locationTypes);
            node.setChildren(filteredChildren);
            if (locationTypes.contains(node.getLocationType()) || !filteredChildren.isEmpty())
            {
                result.add(node);
            }
        }
        return result;
    }

    /** 选择器默认剔除不可选节点（如系统顶级根），其下级提升到上一层 */
    private List<SiteTreeVO> stripNonSelectable(List<SiteTreeVO> nodes)
    {
        List<SiteTreeVO> result = new ArrayList<>();
        for (SiteTreeVO node : nodes)
        {
            List<SiteTreeVO> children = stripNonSelectable(node.getChildren());
            node.setChildren(children);
            boolean selectable = !Integer.valueOf(0).equals(node.getIsSelectable())
                    && !SiteV2Constants.isSystemRoot(node);
            if (selectable)
            {
                result.add(node);
            }
            else
            {
                result.addAll(children);
            }
        }
        return result;
    }

    /** 导入时状态兼容 ENABLED/DISABLED 与启用/停用；留空返回 null 表示不指定 */
    private String normalizeStatus(String raw)
    {
        String value = trimToNull(raw);
        if (value == null)
        {
            return null;
        }
        if (STATUS_ENABLED.equalsIgnoreCase(value) || "启用".equals(value))
        {
            return STATUS_ENABLED;
        }
        if (STATUS_DISABLED.equalsIgnoreCase(value) || "停用".equals(value))
        {
            return STATUS_DISABLED;
        }
        throw new ServiceException("地点状态只能是 ENABLED（启用）或 DISABLED（停用）");
    }

    private String trimToNull(String value)
    {
        String trimmed = value == null ? null : value.trim();
        return StringUtils.isEmpty(trimmed) ? null : trimmed;
    }

    private String importErrorMessage(Exception e)
    {
        if (e instanceof ServiceException && StringUtils.isNotEmpty(e.getMessage()))
        {
            return e.getMessage();
        }
        return "数据处理失败，请检查该行数据";
    }

    /** 导入结果摘要（前端以 HTML 弹窗展示，用户输入需转义） */
    private String buildImportMessage(int[] counters, List<String> failures)
    {
        StringBuilder message = new StringBuilder();
        message.append("导入完成：新增 ").append(counters[0]).append(" 条，更新 ").append(counters[1])
                .append(" 条，失败 ").append(failures.size()).append(" 条");
        if (!failures.isEmpty())
        {
            message.append("<br/>失败明细：");
            int limit = Math.min(failures.size(), 20);
            for (int i = 0; i < limit; i++)
            {
                message.append("<br/>").append(i + 1).append(". ").append(escapeHtml(failures.get(i)));
            }
            if (failures.size() > limit)
            {
                message.append("<br/>……其余 ").append(failures.size() - limit).append(" 条从略");
            }
        }
        return message.toString();
    }

    private String escapeHtml(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * 业务引用守卫：逐模块询问（库存余额、生产单据），任一命中即阻断
     */
    private void assertNoBusinessReference(Long siteId, String action)
    {
        for (SiteReferenceGuard guard : siteReferenceGuards)
        {
            String reason = guard.blockingReason(siteId);
            if (StringUtils.isNotEmpty(reason))
            {
                throw new ServiceException(String.format("地点存在业务引用（%s），禁止%s，请先处理相关单据或库存",
                        reason, action));
            }
        }
    }

    private Site requireSite(Long id)
    {
        Site site = id == null ? null : siteMapper.selectById(id);
        if (site == null)
        {
            throw new ServiceException("地点记录不存在或已删除：" + id);
        }
        return site;
    }

    private void validateUsageCode(String usageCode)
    {
        if (StringUtils.isEmpty(usageCode) || !USAGE_CODES.contains(usageCode))
        {
            throw new ServiceException("地点用途不合法：" + usageCode);
        }
    }

    private void validateStatus(String status)
    {
        if (!STATUS_ENABLED.equals(status) && !STATUS_DISABLED.equals(status))
        {
            throw new ServiceException("地点状态只能是 ENABLED（启用）或 DISABLED（停用）");
        }
    }

    private void appendLog(Site site, String operationType, String beforeJson, String afterJson,
                           String reason, String operator)
    {
        SiteChangeLog log = new SiteChangeLog();
        log.setSiteId(site.getId());
        log.setSiteCode(site.getSiteCode());
        log.setOperationType(operationType);
        log.setBeforeSnapshot(beforeJson);
        log.setAfterSnapshot(afterJson);
        log.setChangeReason(reason);
        log.setOperator(StringUtils.isNotEmpty(operator) ? operator : "SYSTEM");
        log.setOperateTime(new Date());
        siteChangeLogMapper.insert(log);
    }

    /** 档案快照：只取业务字段，避免把 BaseEntity 的 params 等回显字段写进日志 */
    private Map<String, Object> siteSnapshot(Site site)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", site.getId());
        snapshot.put("siteCode", site.getSiteCode());
        snapshot.put("siteName", site.getSiteName());
        snapshot.put("parentId", site.getParentId());
        snapshot.put("nodePath", site.getNodePath());
        snapshot.put("nodeLevel", site.getNodeLevel());
        snapshot.put("sortOrder", site.getSortOrder());
        snapshot.put("primaryUsage", site.getPrimaryUsage());
        snapshot.put("domainCode", site.getDomainCode());
        snapshot.put("locationType", site.getLocationType());
        snapshot.put("isSelectable", site.getIsSelectable());
        snapshot.put("qrContent", site.getQrContent());
        snapshot.put("longitude", site.getLongitude());
        snapshot.put("latitude", site.getLatitude());
        snapshot.put("address", site.getAddress());
        snapshot.put("managerName", site.getManagerName());
        snapshot.put("status", site.getStatus());
        snapshot.put("remark", site.getRemark());
        return snapshot;
    }

    /** 用途快照 */
    private List<Map<String, Object>> usageSnapshot(List<SiteUsage> usages)
    {
        List<Map<String, Object>> snapshot = new ArrayList<>();
        for (SiteUsage usage : usages)
        {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("usageCode", usage.getUsageCode());
            item.put("isPrimary", usage.getIsPrimary());
            item.put("status", usage.getStatus());
            item.put("remark", usage.getRemark());
            snapshot.add(item);
        }
        return snapshot;
    }

    private String toJson(Object value)
    {
        if (value == null)
        {
            return null;
        }
        try
        {
            return objectMapper.writeValueAsString(value);
        }
        catch (Exception e)
        {
            log.warn("地点变更快照序列化失败，回落字符串形式: type={}", value.getClass().getName(), e);
            return String.valueOf(value);
        }
    }

    private String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("SiteServiceImpl 获取当前登录用户名失败，回落 SYSTEM", e);
            return "SYSTEM";
        }
    }

    /** 导入过程中的一行：保留 Excel 行号用于失败提示 */
    private static final class ImportRow
    {
        private final int rowNo;

        private final String code;

        private final SiteExcelVO data;

        private ImportRow(int rowNo, String code, SiteExcelVO data)
        {
            this.rowNo = rowNo;
            this.code = code;
            this.data = data;
        }
    }
}
