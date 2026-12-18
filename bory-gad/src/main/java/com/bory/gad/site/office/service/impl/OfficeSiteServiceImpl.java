package com.bory.gad.site.office.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.site.office.constants.OfficeSiteConstants;
import com.bory.gad.site.office.domain.OfficeSite;
import com.bory.gad.site.office.domain.OfficeSiteHistory;
import com.bory.gad.site.office.dto.OfficeSiteActionRequest;
import com.bory.gad.site.office.dto.OfficeSiteCreateRequest;
import com.bory.gad.site.office.dto.OfficeSiteUpdateRequest;
import com.bory.gad.site.office.gateway.LocationValidationResult;
import com.bory.gad.site.office.gateway.OfficeSiteLocationGateway;
import com.bory.gad.site.office.gateway.OfficeSiteBlockerGateway;
import com.bory.gad.site.office.mapper.OfficeSiteHistoryMapper;
import com.bory.gad.site.office.mapper.OfficeSiteMapper;
import com.bory.gad.site.office.service.IOfficeSiteService;
import com.bory.gad.site.office.vo.OfficeSiteActionVO;
import com.bory.gad.site.office.vo.OfficeSiteBlockerVO;
import com.bory.gad.site.office.vo.OfficeSiteDetailVO;
import com.bory.gad.site.office.vo.OfficeSiteHistoryVO;
import com.bory.gad.site.office.vo.OfficeSiteListVO;
import com.bory.gad.site.office.vo.OfficeSitePurposeOptionVO;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 办公场所档案实现。
 *
 * <p>与车辆模块保持同一工程口径：
 * controller 显式传 companyId、MyBatis-Plus 直接操作 Mapper、
 * 版本条件更新 + 状态条件更新、历史追加写入。
 *
 * <p>两处刻意 fail-closed：
 * <ol>
 *   <li>地点主档（site）校验端口没有实现时，新建/启用直接拒绝（fail-closed）。</li>
 *   <li>业务阻止检查端口没有实现时，暂停/关闭直接拒绝 —— 不能默认「没有未来预约」。</li>
 * </ol>
 */
@Service
public class OfficeSiteServiceImpl implements IOfficeSiteService {

    private static final Logger log = LoggerFactory.getLogger(OfficeSiteServiceImpl.class);

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private final OfficeSiteMapper officeSiteMapper;

    private final OfficeSiteHistoryMapper historyMapper;

    private final ObjectMapper objectMapper;

    private final ObjectProvider<OfficeSiteLocationGateway> locationGatewayProvider;

    private final ObjectProvider<OfficeSiteBlockerGateway> blockerGatewayProvider;

    public OfficeSiteServiceImpl(
            OfficeSiteMapper officeSiteMapper,
            OfficeSiteHistoryMapper historyMapper,
            ObjectMapper objectMapper,
            ObjectProvider<OfficeSiteLocationGateway> locationGatewayProvider,
            ObjectProvider<OfficeSiteBlockerGateway> blockerGatewayProvider) {
        this.officeSiteMapper = officeSiteMapper;
        this.historyMapper = historyMapper;
        this.objectMapper = objectMapper;
        this.locationGatewayProvider = locationGatewayProvider;
        this.blockerGatewayProvider = blockerGatewayProvider;
    }

    @Override
    public Page<OfficeSiteListVO> pageInCompany(Long companyId, long pageNum, long pageSize,
                                                String keyword, String purposeCode, String status,
                                                Long locationId) {
        assertCompany(companyId);
        String keywordValue = trimToNull(keyword);
        String purposeValue = trimToNull(purposeCode);
        String statusValue = trimToNull(status);
        if (statusValue != null && !OfficeSiteConstants.ALL_STATUSES.contains(statusValue)) {
            throw new ServiceException("未知的档案状态：" + statusValue);
        }

        Page<OfficeSite> page = officeSiteMapper.selectPage(
                new Page<OfficeSite>(pageNum, pageSize),
                Wrappers.<OfficeSite>lambdaQuery()
                        .eq(OfficeSite::getCompanyId, companyId)
                        .eq(locationId != null, OfficeSite::getLocationId, locationId)
                        .eq(purposeValue != null, OfficeSite::getPurposeCode, purposeValue)
                        .eq(statusValue != null, OfficeSite::getStatus, statusValue)
                        .and(keywordValue != null, w -> w
                                .like(OfficeSite::getSiteName, keywordValue)
                                .or().like(OfficeSite::getSiteCode, keywordValue)
                                .or().like(OfficeSite::getAddressDetail, keywordValue))
                        .orderByDesc(OfficeSite::getCreatedAt));

        Map<String, String> purposeNames = loadPurposeNames();
        Page<OfficeSiteListVO> result = new Page<OfficeSiteListVO>(
                page.getCurrent(), page.getSize(), page.getTotal());
        List<OfficeSiteListVO> rows = new ArrayList<OfficeSiteListVO>();
        for (OfficeSite site : page.getRecords()) {
            rows.add(toListVO(site, purposeNames));
        }
        result.setRecords(rows);
        return result;
    }

    @Override
    public OfficeSiteDetailVO getDetailInCompany(Long companyId, Long id) {
        OfficeSite site = getInCompany(companyId, id);
        OfficeSiteDetailVO vo = toDetailVO(site);
        vo.setLocationName(resolveLocationName(companyId, site.getLocationId()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createInCompany(OfficeSiteCreateRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long companyId = requireCompany(request.getCompanyId());
        Long locationId = requireId(request.getLocationId(), "地点ID");
        String purposeCode = requireText(request.getPurposeCode(), "用途编码", 64);
        String siteName = requireText(request.getOfficeLocationName(), "办公场所名称", 128);
        String contactPhone = optionalText(request.getContactPhone(), "联系电话", 32);
        String description = optionalText(request.getDescription(), "场所说明", 1000);
        String siteType = optionalText(request.getSiteType(), "场所类型", 32);
        String addressDetail = optionalText(request.getAddressDetail(), "详细地址", 500);
        String remark = optionalText(request.getRemark(), "备注", 500);
        LocalDate effectiveDate = parseDate(request.getEffectiveDate());

        validateLocation(companyId, locationId);
        assertNoDuplicate(companyId, locationId, purposeCode, null);

        Long userId = requireUserId();
        OfficeSite site = new OfficeSite();
        Long id = IdWorker.getId();
        site.setId(id);
        site.setCompanyId(companyId);
        site.setLocationId(locationId);
        // DDL 要求 site_code NOT NULL 且全局唯一；设计文档明确不编业务号，
        // 因此只用 OS+雪花ID 作为稳定技术编号，不引入第二套业务编码语义。
        site.setSiteCode("OS" + id);
        site.setSiteName(siteName);
        site.setPurposeCode(purposeCode);
        site.setSiteType(siteType);
        site.setAddressDetail(addressDetail);
        site.setContactEmployeeId(request.getContactEmployeeId());
        site.setContactPhone(contactPhone);
        site.setDescription(description);
        site.setStatus(OfficeSiteConstants.STATUS_DRAFT);
        site.setEffectiveDate(effectiveDate);
        site.setRemark(remark);
        site.setVersionNo(1);
        site.setCreatedBy(userId);
        site.setCreatedAt(LocalDateTime.now());
        site.setUpdatedBy(userId);
        site.setUpdatedAt(site.getCreatedAt());
        officeSiteMapper.insert(site);

        writeHistory(site, null, "建档", OfficeSiteConstants.CHANGE_CREATED, userId);
        return id.toString();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateInCompany(Long id, OfficeSiteUpdateRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long companyId = requireCompany(request.getCompanyId());
        OfficeSite site = getInCompany(companyId, id);
        if (!OfficeSiteConstants.canUpdate(site.getStatus())) {
            throw new ServiceException("当前状态（" + site.getStatus() + "）不允许修改档案");
        }
        if (request.getVersion() == null) {
            throw new ServiceException("版本号不能为空");
        }
        if (!request.getVersion().equals(site.getVersionNo())) {
            throw new ServiceException("档案已被他人修改，请刷新后重试");
        }
        if (request.getLocationId() != null && !request.getLocationId().equals(site.getLocationId())) {
            throw new ServiceException("办公场所关联的地点不允许变更，请另建档案");
        }
        if (request.getPurposeCode() != null && !request.getPurposeCode().equals(site.getPurposeCode())) {
            throw new ServiceException("办公场所用途不允许变更，请另建档案");
        }

        String siteName = requireText(request.getOfficeLocationName(), "办公场所名称", 128);
        String contactPhone = optionalText(request.getContactPhone(), "联系电话", 32);
        String description = optionalText(request.getDescription(), "场所说明", 1000);
        String siteType = optionalText(request.getSiteType(), "场所类型", 32);
        String addressDetail = optionalText(request.getAddressDetail(), "详细地址", 500);
        String remark = optionalText(request.getRemark(), "备注", 500);
        LocalDate effectiveDate = parseDate(request.getEffectiveDate());

        Map<String, Object> before = snapshot(site);
        Long userId = requireUserId();
        LocalDateTime now = LocalDateTime.now();
        int rows = officeSiteMapper.update(null, Wrappers.<OfficeSite>lambdaUpdate()
                .eq(OfficeSite::getId, id)
                .eq(OfficeSite::getCompanyId, companyId)
                .eq(OfficeSite::getVersionNo, site.getVersionNo())
                .set(OfficeSite::getSiteName, siteName)
                .set(OfficeSite::getContactEmployeeId, request.getContactEmployeeId())
                .set(OfficeSite::getContactPhone, contactPhone)
                .set(OfficeSite::getDescription, description)
                .set(OfficeSite::getSiteType, siteType)
                .set(OfficeSite::getAddressDetail, addressDetail)
                .set(OfficeSite::getEffectiveDate, effectiveDate)
                .set(OfficeSite::getRemark, remark)
                .set(OfficeSite::getUpdatedBy, userId)
                .set(OfficeSite::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows != 1) {
            throw new ServiceException("档案已被他人修改，请刷新后重试");
        }

        site.setSiteName(siteName);
        site.setContactEmployeeId(request.getContactEmployeeId());
        site.setContactPhone(contactPhone);
        site.setDescription(description);
        site.setSiteType(siteType);
        site.setAddressDetail(addressDetail);
        site.setEffectiveDate(effectiveDate);
        site.setRemark(remark);
        site.setUpdatedBy(userId);
        site.setUpdatedAt(now);
        site.setVersionNo(site.getVersionNo() + 1);
        writeHistory(site, before, "修改档案信息", OfficeSiteConstants.CHANGE_UPDATED, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OfficeSiteActionVO activateInCompany(Long companyId, Long id, OfficeSiteActionRequest request) {
        assertCompany(companyId);
        OfficeSite site = getInCompany(companyId, id);
        if (OfficeSiteConstants.STATUS_ACTIVE.equals(site.getStatus())) {
            return OfficeSiteActionVO.success("档案已处于启用状态", site.getStatus());
        }
        if (!OfficeSiteConstants.canActivate(site.getStatus())) {
            throw new ServiceException("当前状态（" + site.getStatus() + "）不允许启用");
        }
        checkExpectedVersion(request, site);
        validateLocation(companyId, site.getLocationId());

        Long userId = requireUserId();
        Map<String, Object> before = snapshot(site);
        LocalDateTime now = LocalDateTime.now();
        int rows = officeSiteMapper.update(null, Wrappers.<OfficeSite>lambdaUpdate()
                .eq(OfficeSite::getId, id)
                .eq(OfficeSite::getCompanyId, companyId)
                .eq(OfficeSite::getStatus, site.getStatus())
                .eq(OfficeSite::getVersionNo, site.getVersionNo())
                .set(OfficeSite::getStatus, OfficeSiteConstants.STATUS_ACTIVE)
                .set(OfficeSite::getStatusReason, trimToNull(request == null ? null : request.getReason()))
                .set(OfficeSite::getSuspendedAt, null)
                .set(OfficeSite::getUpdatedBy, userId)
                .set(OfficeSite::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows != 1) {
            throw new ServiceException("档案状态刚被他人修改，请刷新后重试");
        }

        site.setStatus(OfficeSiteConstants.STATUS_ACTIVE);
        site.setStatusReason(trimToNull(request == null ? null : request.getReason()));
        site.setSuspendedAt(null);
        site.setUpdatedBy(userId);
        site.setUpdatedAt(now);
        site.setVersionNo(site.getVersionNo() + 1);
        writeHistory(site, before, "启用档案", OfficeSiteConstants.CHANGE_ACTIVATED, userId);
        return OfficeSiteActionVO.success("已启用", site.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OfficeSiteActionVO suspendInCompany(Long companyId, Long id, OfficeSiteActionRequest request) {
        assertCompany(companyId);
        OfficeSite site = getInCompany(companyId, id);
        if (OfficeSiteConstants.STATUS_SUSPENDED.equals(site.getStatus())) {
            return OfficeSiteActionVO.success("档案已处于暂停状态", site.getStatus());
        }
        if (!OfficeSiteConstants.canSuspend(site.getStatus())) {
            throw new ServiceException("当前状态（" + site.getStatus() + "）不允许暂停");
        }
        String reason = requireText(request == null ? null : request.getReason(), "暂停原因", 500);
        checkExpectedVersion(request, site);
        List<OfficeSiteBlockerVO> blockers = findBlockers(companyId, id, OfficeSiteConstants.ACTION_SUSPEND);
        if (!blockers.isEmpty()) {
            return OfficeSiteActionVO.blocked(
                    "存在未来预约或未完成业务，不能暂停", blockers, site.getStatus());
        }

        Long userId = requireUserId();
        Map<String, Object> before = snapshot(site);
        LocalDateTime now = LocalDateTime.now();
        int rows = officeSiteMapper.update(null, Wrappers.<OfficeSite>lambdaUpdate()
                .eq(OfficeSite::getId, id)
                .eq(OfficeSite::getCompanyId, companyId)
                .eq(OfficeSite::getStatus, site.getStatus())
                .eq(OfficeSite::getVersionNo, site.getVersionNo())
                .set(OfficeSite::getStatus, OfficeSiteConstants.STATUS_SUSPENDED)
                .set(OfficeSite::getStatusReason, reason)
                .set(OfficeSite::getSuspendedAt, now)
                .set(OfficeSite::getUpdatedBy, userId)
                .set(OfficeSite::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows != 1) {
            throw new ServiceException("档案状态刚被他人修改，请刷新后重试");
        }

        site.setStatus(OfficeSiteConstants.STATUS_SUSPENDED);
        site.setStatusReason(reason);
        site.setSuspendedAt(now);
        site.setUpdatedBy(userId);
        site.setUpdatedAt(now);
        site.setVersionNo(site.getVersionNo() + 1);
        writeHistory(site, before, reason, OfficeSiteConstants.CHANGE_SUSPENDED, userId);
        return OfficeSiteActionVO.success("已暂停", site.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OfficeSiteActionVO closeInCompany(Long companyId, Long id, OfficeSiteActionRequest request) {
        assertCompany(companyId);
        OfficeSite site = getInCompany(companyId, id);
        if (OfficeSiteConstants.STATUS_CLOSED.equals(site.getStatus())) {
            return OfficeSiteActionVO.success("档案已关闭", site.getStatus());
        }
        if (!OfficeSiteConstants.canClose(site.getStatus())) {
            throw new ServiceException("当前状态（" + site.getStatus() + "）不允许关闭；草稿请直接作废");
        }
        String reason = requireText(request == null ? null : request.getReason(), "关闭原因", 500);
        checkExpectedVersion(request, site);
        List<OfficeSiteBlockerVO> blockers = findBlockers(companyId, id, OfficeSiteConstants.ACTION_CLOSE);
        if (!blockers.isEmpty()) {
            return OfficeSiteActionVO.blocked(
                    "存在未完成业务，不能关闭", blockers, site.getStatus());
        }

        Long userId = requireUserId();
        Map<String, Object> before = snapshot(site);
        LocalDateTime now = LocalDateTime.now();
        int rows = officeSiteMapper.update(null, Wrappers.<OfficeSite>lambdaUpdate()
                .eq(OfficeSite::getId, id)
                .eq(OfficeSite::getCompanyId, companyId)
                .eq(OfficeSite::getStatus, site.getStatus())
                .eq(OfficeSite::getVersionNo, site.getVersionNo())
                .set(OfficeSite::getStatus, OfficeSiteConstants.STATUS_CLOSED)
                .set(OfficeSite::getStatusReason, reason)
                .set(OfficeSite::getClosedAt, now)
                .set(OfficeSite::getUpdatedBy, userId)
                .set(OfficeSite::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (rows != 1) {
            throw new ServiceException("档案状态刚被他人修改，请刷新后重试");
        }

        site.setStatus(OfficeSiteConstants.STATUS_CLOSED);
        site.setStatusReason(reason);
        site.setClosedAt(now);
        site.setUpdatedBy(userId);
        site.setUpdatedAt(now);
        site.setVersionNo(site.getVersionNo() + 1);
        writeHistory(site, before, reason, OfficeSiteConstants.CHANGE_CLOSED, userId);
        return OfficeSiteActionVO.success("已关闭", site.getStatus());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        OfficeSite site = getInCompany(companyId, id);
        return availableActions(site);
    }

    @Override
    public Page<OfficeSiteHistoryVO> historyInCompany(Long companyId, Long id,
                                                      long pageNum, long pageSize) {
        assertCompany(companyId);
        requireId(id, "档案ID");
        Page<OfficeSiteHistory> page = historyMapper.selectPage(
                new Page<OfficeSiteHistory>(pageNum, pageSize),
                Wrappers.<OfficeSiteHistory>lambdaQuery()
                        .eq(OfficeSiteHistory::getCompanyId, companyId)
                        .eq(OfficeSiteHistory::getOfficeSiteId, id)
                        .orderByDesc(OfficeSiteHistory::getSubmittedAt));

        Page<OfficeSiteHistoryVO> result = new Page<OfficeSiteHistoryVO>(
                page.getCurrent(), page.getSize(), page.getTotal());
        List<OfficeSiteHistoryVO> rows = new ArrayList<OfficeSiteHistoryVO>();
        for (OfficeSiteHistory history : page.getRecords()) {
            rows.add(toHistoryVO(history));
        }
        result.setRecords(rows);
        return result;
    }

    @Override
    public List<OfficeSitePurposeOptionVO> purposeOptions() {
        List<OfficeSitePurposeOptionVO> options = officeSiteMapper.selectPurposeOptions();
        return options == null ? Collections.<OfficeSitePurposeOptionVO>emptyList() : options;
    }

    // ------------------------------------------------------------ 映射与规则

    private OfficeSite getInCompany(Long companyId, Long id) {
        assertCompany(companyId);
        requireId(id, "档案ID");
        OfficeSite site = officeSiteMapper.selectById(id);
        if (site == null || !companyId.equals(site.getCompanyId())) {
            throw new ServiceException("办公场所不存在或不属于当前公司");
        }
        return site;
    }

    private OfficeSiteListVO toListVO(OfficeSite site, Map<String, String> purposeNames) {
        OfficeSiteListVO vo = new OfficeSiteListVO();
        vo.setId(idToString(site.getId()));
        vo.setOfficeLocationCode(site.getSiteCode());
        vo.setOfficeLocationName(site.getSiteName());
        vo.setCompanyId(idToString(site.getCompanyId()));
        vo.setLocationId(idToString(site.getLocationId()));
        vo.setPurposeCode(site.getPurposeCode());
        vo.setPurposeName(purposeNames.get(site.getPurposeCode()));
        vo.setStatus(site.getStatus());
        vo.setContactEmployeeId(idToString(site.getContactEmployeeId()));
        vo.setContactPhone(site.getContactPhone());
        vo.setDescription(site.getDescription());
        vo.setSiteType(site.getSiteType());
        vo.setAddressDetail(site.getAddressDetail());
        vo.setEffectiveDate(formatDate(site.getEffectiveDate()));
        vo.setRemark(site.getRemark());
        vo.setCreatedAt(formatDateTime(site.getCreatedAt()));
        vo.setUpdatedAt(formatDateTime(site.getUpdatedAt()));
        vo.setAvailableActions(availableActions(site));
        return vo;
    }

    private OfficeSiteDetailVO toDetailVO(OfficeSite site) {
        Map<String, String> purposeNames = loadPurposeNames();
        OfficeSiteDetailVO vo = new OfficeSiteDetailVO();
        vo.setId(idToString(site.getId()));
        vo.setOfficeLocationCode(site.getSiteCode());
        vo.setOfficeLocationName(site.getSiteName());
        vo.setCompanyId(idToString(site.getCompanyId()));
        vo.setLocationId(idToString(site.getLocationId()));
        vo.setPurposeCode(site.getPurposeCode());
        vo.setPurposeName(purposeNames.get(site.getPurposeCode()));
        vo.setStatus(site.getStatus());
        vo.setContactEmployeeId(idToString(site.getContactEmployeeId()));
        vo.setContactPhone(site.getContactPhone());
        vo.setDescription(site.getDescription());
        vo.setSiteType(site.getSiteType());
        vo.setAddressDetail(site.getAddressDetail());
        vo.setEffectiveDate(formatDate(site.getEffectiveDate()));
        vo.setRemark(site.getRemark());
        vo.setCreatedAt(formatDateTime(site.getCreatedAt()));
        vo.setUpdatedAt(formatDateTime(site.getUpdatedAt()));
        vo.setAvailableActions(availableActions(site));
        vo.setStatusReason(site.getStatusReason());
        vo.setSuspendedAt(formatDateTime(site.getSuspendedAt()));
        vo.setSuspendedReason(OfficeSiteConstants.STATUS_SUSPENDED.equals(site.getStatus())
                ? site.getStatusReason() : null);
        vo.setClosedAt(formatDateTime(site.getClosedAt()));
        vo.setClosedReason(OfficeSiteConstants.STATUS_CLOSED.equals(site.getStatus())
                ? site.getStatusReason() : null);
        vo.setVersion(site.getVersionNo());
        return vo;
    }

    /**
     * 可用动作只按状态计算。权限交集尚未接入：当前 SecurityUtils 是否暴露 permissions 未核实。
     * 执行入口仍然有 @PreAuthorize，越权点击会被后端拒绝；这一点必须在联调前补齐。
     */
    private List<String> availableActions(OfficeSite site) {
        List<String> actions = new ArrayList<String>();
        if (OfficeSiteConstants.canUpdate(site.getStatus())) {
            actions.add(OfficeSiteConstants.ACTION_EDIT);
        }
        if (OfficeSiteConstants.canActivate(site.getStatus())) {
            actions.add(OfficeSiteConstants.ACTION_ACTIVATE);
        }
        if (OfficeSiteConstants.canSuspend(site.getStatus())) {
            actions.add(OfficeSiteConstants.ACTION_SUSPEND);
        }
        if (OfficeSiteConstants.canClose(site.getStatus())) {
            actions.add(OfficeSiteConstants.ACTION_CLOSE);
        }
        return actions;
    }

    private Map<String, String> loadPurposeNames() {
        Map<String, String> names = new HashMap<String, String>();
        List<OfficeSitePurposeOptionVO> options = officeSiteMapper.selectPurposeOptions();
        if (options != null) {
            for (OfficeSitePurposeOptionVO option : options) {
                names.put(option.getCode(), option.getLabel());
            }
        }
        return names;
    }

    private String resolveLocationName(Long companyId, Long locationId) {
        OfficeSiteLocationGateway gateway = locationGatewayProvider.getIfAvailable();
        if (gateway == null) {
            return null;
        }
        try {
            LocationValidationResult result = gateway.validateForBusiness(companyId, locationId);
            return result != null && result.isValid() ? result.getLocationName() : null;
        } catch (Exception ex) {
            log.warn("解析办公场所地点名称失败，地点名称留空: companyId={}, locationId={}",
                    companyId, locationId, ex);
            return null;
        }
    }

    private void validateLocation(Long companyId, Long locationId) {
        OfficeSiteLocationGateway gateway = locationGatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("地点主档服务尚未接入，办公场所暂不能新增或启用");
        }
        LocationValidationResult result = gateway.validateForBusiness(companyId, locationId);
        if (result == null || !result.isValid()) {
            String message = result == null ? null : result.getMessage();
            throw new ServiceException(message == null || message.isEmpty()
                    ? "地点不存在或已停用" : message);
        }
    }

    private List<OfficeSiteBlockerVO> findBlockers(Long companyId, Long siteId, String actionCode) {
        OfficeSiteBlockerGateway gateway = blockerGatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("业务阻止检查服务尚未接入，暂不能执行暂停或关闭");
        }
        List<OfficeSiteBlockerVO> blockers = gateway.findBlockers(companyId, siteId, actionCode);
        return blockers == null ? Collections.<OfficeSiteBlockerVO>emptyList() : blockers;
    }

    private void assertNoDuplicate(Long companyId, Long locationId, String purposeCode, Long excludeId) {
        Long count = officeSiteMapper.selectCount(Wrappers.<OfficeSite>lambdaQuery()
                .eq(OfficeSite::getCompanyId, companyId)
                .eq(OfficeSite::getLocationId, locationId)
                .eq(OfficeSite::getPurposeCode, purposeCode)
                .ne(excludeId != null, OfficeSite::getId, excludeId));
        if (count != null && count > 0) {
            throw new ServiceException("同公司、同地点、同用途已存在办公场所档案");
        }
    }

    private void checkExpectedVersion(OfficeSiteActionRequest request, OfficeSite site) {
        if (request == null || request.getExpectedVersion() == null) {
            return;
        }
        if (!request.getExpectedVersion().equals(site.getVersionNo())) {
            throw new ServiceException("档案版本已变化，请刷新后重试");
        }
    }

    private void writeHistory(OfficeSite site, Map<String, Object> before,
                              String reason, String changeType, Long userId) {
        OfficeSiteHistory history = new OfficeSiteHistory();
        Long historyId = IdWorker.getId();
        history.setId(historyId);
        history.setCompanyId(site.getCompanyId());
        history.setOfficeSiteId(site.getId());
        history.setChangeNo("CHG" + historyId);
        history.setChangeType(changeType);
        history.setBeforeSnapshot(before == null ? null : serializeSnapshot(before));
        history.setAfterSnapshot(serializeSnapshot(snapshot(site)));
        history.setChangeReason(reason == null || reason.trim().isEmpty() ? "未填写原因" : reason.trim());
        history.setSubmitterId(userId);
        history.setSubmittedAt(LocalDateTime.now());
        history.setEffectiveAt(LocalDateTime.now());
        history.setCreatedAt(LocalDateTime.now());
        historyMapper.insert(history);
    }

    private Map<String, Object> snapshot(OfficeSite site) {
        Map<String, Object> snapshot = new LinkedHashMap<String, Object>();
        snapshot.put("id", idToString(site.getId()));
        snapshot.put("companyId", idToString(site.getCompanyId()));
        snapshot.put("locationId", idToString(site.getLocationId()));
        snapshot.put("siteCode", site.getSiteCode());
        snapshot.put("siteName", site.getSiteName());
        snapshot.put("purposeCode", site.getPurposeCode());
        snapshot.put("status", site.getStatus());
        snapshot.put("versionNo", site.getVersionNo());
        return snapshot;
    }

    private String serializeSnapshot(Map<String, Object> snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception ex) {
            throw new ServiceException("办公场所变更快照序列化失败");
        }
    }

    private OfficeSiteHistoryVO toHistoryVO(OfficeSiteHistory history) {
        OfficeSiteHistoryVO vo = new OfficeSiteHistoryVO();
        vo.setId(idToString(history.getId()));
        vo.setHistoryType(history.getChangeType());
        vo.setOperationName(operationName(history.getChangeType()));
        vo.setOperatorId(idToString(history.getSubmitterId()));
        vo.setOperatorName(null);
        vo.setOperatedAt(formatDateTime(history.getSubmittedAt()));
        vo.setReason(history.getChangeReason());
        vo.setBeforeStatus(statusFromSnapshot(history.getBeforeSnapshot()));
        vo.setAfterStatus(statusFromSnapshot(history.getAfterSnapshot()));
        vo.setChangeSummary(changeSummary(vo.getBeforeStatus(), vo.getAfterStatus(), history.getChangeType()));
        return vo;
    }

    private String operationName(String changeType) {
        if (OfficeSiteConstants.CHANGE_CREATED.equals(changeType)) {
            return "建档";
        }
        if (OfficeSiteConstants.CHANGE_UPDATED.equals(changeType)) {
            return "修改";
        }
        if (OfficeSiteConstants.CHANGE_ACTIVATED.equals(changeType)) {
            return "启用";
        }
        if (OfficeSiteConstants.CHANGE_SUSPENDED.equals(changeType)) {
            return "暂停";
        }
        if (OfficeSiteConstants.CHANGE_CLOSED.equals(changeType)) {
            return "关闭";
        }
        return changeType;
    }

    private String changeSummary(String beforeStatus, String afterStatus, String changeType) {
        if (beforeStatus != null && afterStatus != null && !beforeStatus.equals(afterStatus)) {
            return "状态 " + beforeStatus + " → " + afterStatus;
        }
        if (OfficeSiteConstants.CHANGE_CREATED.equals(changeType)) {
            return "创建档案";
        }
        return "修改档案信息";
    }

    private String statusFromSnapshot(String snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(snapshot);
            JsonNode status = node.get("status");
            return status == null || status.isNull() ? null : status.asText();
        } catch (Exception ex) {
            log.warn("办公场所历史快照状态解析失败，状态留空: snapshotLength={}", snapshot.length(), ex);
            return null;
        }
    }

    // ------------------------------------------------------------ 基础校验

    private Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("公司ID不能为空");
        }
        return companyId;
    }

    private void assertCompany(Long companyId) {
        requireCompany(companyId);
    }

    private Long requireId(Long id, String fieldName) {
        if (id == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return id;
    }

    private String requireText(String value, String fieldName, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(fieldName + "不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "长度不能超过" + maxLength);
        }
        return trimmed;
    }

    private String optionalText(String value, String fieldName, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "长度不能超过" + maxLength);
        }
        return trimmed;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE_FORMATTER);
        } catch (DateTimeParseException ex) {
            throw new ServiceException("生效日期格式必须为 yyyy-MM-dd");
        }
    }

    private Long requireUserId() {
        Long userId = currentUserId();
        if (userId == null) {
            throw new ServiceException("无法获取当前登录用户");
        }
        return userId;
    }

    private Long currentUserId() {
        try {
            return SecurityUtils.getUserId();
        } catch (Exception ex) {
            log.warn("OfficeSiteServiceImpl 获取当前登录用户ID失败，按未登录处理", ex);
            return null;
        }
    }

    private String idToString(Long id) {
        return id == null ? null : id.toString();
    }

    private String formatDateTime(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZone(ZoneId.systemDefault()).format(DATE_TIME_FORMATTER);
    }

    private String formatDate(LocalDate value) {
        return value == null ? null : value.format(DATE_FORMATTER);
    }
}
