package com.bory.gad.vendor.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.vendor.constants.VendorConstants;
import com.bory.gad.vendor.constants.VendorPermissions;
import com.bory.gad.vendor.domain.Vendor;
import com.bory.gad.vendor.domain.VendorAttachment;
import com.bory.gad.vendor.domain.VendorContractRef;
import com.bory.gad.vendor.domain.VendorHistory;
import com.bory.gad.vendor.domain.VendorLocation;
import com.bory.gad.vendor.domain.VendorStatusHistory;
import com.bory.gad.vendor.dto.VendorHistoryPageQuery;
import com.bory.gad.vendor.dto.VendorPageQuery;
import com.bory.gad.vendor.gateway.ContractStatusGateway;
import com.bory.gad.vendor.gateway.DataPermissionGateway;
import com.bory.gad.vendor.gateway.VendorFileGateway;
import com.bory.gad.vendor.gateway.VendorActionPermissionGateway;
import com.bory.gad.vendor.gateway.SupplierGateway;
import com.bory.gad.vendor.gateway.SupplierSnapshot;
import com.bory.gad.vendor.mapper.VendorAttachmentMapper;
import com.bory.gad.vendor.mapper.VendorContractRefMapper;
import com.bory.gad.vendor.mapper.VendorHistoryMapper;
import com.bory.gad.vendor.mapper.VendorLocationMapper;
import com.bory.gad.vendor.mapper.VendorMapper;
import com.bory.gad.vendor.mapper.VendorStatusHistoryMapper;
import com.bory.gad.vendor.service.IVendorQueryService;
import com.bory.gad.vendor.service.VendorActionContext;
import com.bory.gad.vendor.service.VendorDataScope;
import com.bory.gad.vendor.service.VendorStatusMachine;
import com.bory.gad.vendor.vo.VendorActionBlockerVO;
import com.bory.gad.vendor.vo.VendorAttachmentVO;
import com.bory.gad.vendor.vo.VendorAvailableActionVO;
import com.bory.gad.vendor.vo.VendorBlockerQueryVO;
import com.bory.gad.vendor.vo.VendorContractVO;
import com.bory.gad.vendor.vo.VendorDetailVO;
import com.bory.gad.vendor.vo.VendorHistoryPageVO;
import com.bory.gad.vendor.vo.VendorHistoryVO;
import com.bory.gad.vendor.vo.VendorListVO;
import com.bory.gad.vendor.vo.VendorLocationVO;
import com.bory.gad.vendor.vo.VendorSupplierVO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 服务商只读查询实现。
 *
 * <p>公司范围由 {@link VendorDataScope} 表达，且**只由服务端计算**：
 * 请求里的 companyId 一律降级为「可选筛选条件」，先过权限范围再拼进 SQL。
 *
 * <p>分页与详情都走 XML（条件带公司范围，需要逐条核对）；
 * 历史、附件、地点、合同这些固定排序的查询留在注解 Mapper 里。
 *
 * <p>硬约束：
 * <ol>
 *   <li>权限网关缺失时只允许显式 companyId，绝不放大范围；</li>
 *   <li>详情用 selectAccessibleById，不做「先读再在 Java 里丢」；</li>
 *   <li>scope 为空（既非全公司也无任何公司）时直接拒绝，不回退成全部；</li>
 *   <li>敏感字段默认脱敏，只有网关明确允许才返回原值；</li>
 *   <li>地点/附件有返回上限，避免脏数据把响应撑爆；</li>
 *   <li><b>外部模块不可用只降级、不伪造</b>：供应商/文件/合同查不到就标记 unavailable，
 *       绝不让详情失败，也绝不显示成「没有合同」「可以预览」。</li>
 * </ol>
 *
 * <p>N+1 控制：详情固定 4 次本地查询 + 3 次批量远程调用（供应商 1 次、文件 1 次、合同 1 次），
 * 与记录条数无关。任何「for 循环里调远程」的写法都会在自检脚本第 17 类里被拦下。
 */
@Service
public class VendorQueryServiceImpl implements IVendorQueryService {

    private static final Logger log = LoggerFactory.getLogger(VendorQueryServiceImpl.class);

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private static final int MAX_LOCATIONS = 50;

    private static final int MAX_ATTACHMENTS = 100;

    private static final int MAX_CONTRACTS = 200;

    private static final long MAX_PAGE_SIZE = 200L;

    private static final int REASON_MAX_LENGTH = 120;

    /** 详情页动作展示顺序：启用 → 暂停 → 关闭。与状态矩阵无关，只为按钮排列稳定。 */
    private static final List<String> ACTION_DISPLAY_ORDER = Collections.unmodifiableList(Arrays.asList(
            VendorConstants.ACTION_ACTIVATE,
            VendorConstants.ACTION_SUSPEND,
            VendorConstants.ACTION_CLOSE));

    private final VendorMapper providerMapper;

    private final VendorLocationMapper locationMapper;

    private final VendorAttachmentMapper attachmentMapper;

    private final VendorContractRefMapper contractRefMapper;

    private final VendorHistoryMapper historyMapper;

    private final VendorStatusHistoryMapper statusHistoryMapper;

    private final VendorActionCheckService actionCheckService;

    private final ObjectProvider<DataPermissionGateway> dataPermissionProvider;

    private final ObjectProvider<SupplierGateway> supplierProvider;

    private final ObjectProvider<VendorFileGateway> fileProvider;

    private final ObjectProvider<ContractStatusGateway> contractProvider;

    private final ObjectProvider<VendorActionPermissionGateway> actionPermissionProvider;

    public VendorQueryServiceImpl(
            VendorMapper providerMapper,
            VendorLocationMapper locationMapper,
            VendorAttachmentMapper attachmentMapper,
            VendorContractRefMapper contractRefMapper,
            VendorHistoryMapper historyMapper,
            VendorStatusHistoryMapper statusHistoryMapper,
            VendorActionCheckService actionCheckService,
            ObjectProvider<DataPermissionGateway> dataPermissionProvider,
            ObjectProvider<SupplierGateway> supplierProvider,
            ObjectProvider<VendorFileGateway> fileProvider,
            ObjectProvider<ContractStatusGateway> contractProvider,
            ObjectProvider<VendorActionPermissionGateway> actionPermissionProvider) {
        this.providerMapper = providerMapper;
        this.locationMapper = locationMapper;
        this.attachmentMapper = attachmentMapper;
        this.contractRefMapper = contractRefMapper;
        this.historyMapper = historyMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.actionCheckService = actionCheckService;
        this.dataPermissionProvider = dataPermissionProvider;
        this.supplierProvider = supplierProvider;
        this.fileProvider = fileProvider;
        this.contractProvider = contractProvider;
        this.actionPermissionProvider = actionPermissionProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VendorListVO> pageInCompany(VendorPageQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        String status = trimToNull(query.getStatus());
        if (status != null && !VendorConstants.ALL_STATUSES.contains(status)) {
            throw new ServiceException("未知的服务商状态：" + status);
        }

        long pageNum = query.getPageNum() < 1L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize();
        if (pageSize < 1L) {
            pageSize = 20L;
        }
        if (pageSize > MAX_PAGE_SIZE) {
            pageSize = MAX_PAGE_SIZE;
        }

        VendorDataScope scope = resolveScope(query.getCompanyId());

        Page<Vendor> pageRequest = new Page<Vendor>(pageNum, pageSize);
        IPage<Vendor> page =
                providerMapper.selectPageAccessible(pageRequest, query, scope);

        Page<VendorListVO> result = new Page<VendorListVO>(
                page.getCurrent(), page.getSize(), page.getTotal());
        List<VendorListVO> rows = new ArrayList<VendorListVO>();
        List<Vendor> records = page.getRecords();
        if (records != null) {
            for (Vendor entity : records) {
                rows.add(toListVO(entity));
            }
        }
        result.setRecords(rows);
        return result;
    }

    /**
     * 详情聚合。
     *
     * <p><b>刻意不加 @Transactional</b>：本方法要调 3 个外部模块，
     * 把远程等待包进数据库事务，会让一个慢接口占着连接和事务上下文，
     * 高峰期直接拖垮连接池。本地 4 条读之间允许有微小时间差，
     * 详情页作为「某一刻的视图」是业务可接受的（写操作仍然全部走条件更新）。
     */
    @Override
    public VendorDetailVO getDetailInCompany(Long companyId, Long id) {
        Vendor entity = requireAccessible(companyId, id);

        VendorDetailVO vo = new VendorDetailVO();
        vo.setId(idToString(entity.getId()));
        vo.setProviderNo(entity.getProviderNo());
        vo.setCompanyId(idToString(entity.getCompanyId()));
        vo.setSupplierId(idToString(entity.getSupplierId()));
        vo.setSupplierCode(entity.getSupplierCodeSnapshot());
        vo.setSupplierName(entity.getSupplierNameSnapshot());
        vo.setSupplierTaxNo(entity.getSupplierTaxNoSnapshot());
        vo.setSupplierContactId(idToString(entity.getSupplierContactId()));
        vo.setSupplierContactName(entity.getSupplierContactNameSnapshot());
        vo.setSupplierContactMobile(entity.getSupplierContactMobileSnapshot());
        vo.setProviderName(entity.getProviderName());
        vo.setCategoryId(idToString(entity.getCategoryId()));
        vo.setCategoryCode(entity.getCategoryCodeSnapshot());
        vo.setCategoryName(entity.getCategoryNameSnapshot());
        vo.setServicePhone(entity.getServicePhone());
        vo.setContactEmail(entity.getContactEmail());
        vo.setServiceScopeDescription(entity.getServiceScopeDescription());
        vo.setDescription(entity.getDescription());
        vo.setStatus(entity.getStatus());
        vo.setStatusDescription(VendorConstants.statusDescription(entity.getStatus()));
        vo.setStatusReason(entity.getStatusReason());
        vo.setStatusChangedAt(formatDateTime(entity.getStatusChangedAt()));
        vo.setVersion(entity.getVersionNo());
        vo.setCreatedAt(formatDateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(formatDateTime(entity.getUpdatedAt()));

        List<VendorLocationVO> locationVOs = new ArrayList<VendorLocationVO>();
        List<String> locationIds = new ArrayList<String>();
        List<VendorLocation> locations =
                locationMapper.selectByVendorId(entity.getId(), MAX_LOCATIONS);
        if (locations != null) {
            for (VendorLocation location : locations) {
                locationVOs.add(toLocationVO(location));
                locationIds.add(idToString(location.getLocationId()));
            }
        }
        vo.setServiceLocations(locationVOs);
        vo.setServiceLocationIds(locationIds);

        List<VendorAttachmentVO> attachmentVOs =
                buildAttachments(entity.getCompanyId(),
                        attachmentMapper.selectByVendorId(entity.getId(), MAX_ATTACHMENTS));
        List<String> fileIds = new ArrayList<String>();
        for (VendorAttachmentVO attachmentVO : attachmentVOs) {
            fileIds.add(attachmentVO.getFileId());
        }
        vo.setAttachments(attachmentVOs);
        vo.setAttachmentFileIds(fileIds);

        vo.setSupplier(buildSupplier(entity));
        vo.setContracts(buildContracts(entity.getCompanyId(),
                contractRefMapper.selectByVendorId(entity.getId(), MAX_CONTRACTS)));

        applySensitiveMask(vo);
        return vo;
    }

    @Override
    public List<VendorLocationVO> listLocationsInCompany(Long companyId, Long id) {
        Vendor entity = requireAccessible(companyId, id);
        List<VendorLocationVO> result = new ArrayList<VendorLocationVO>();
        List<VendorLocation> locations =
                locationMapper.selectByVendorId(entity.getId(), MAX_LOCATIONS);
        if (locations != null) {
            for (VendorLocation location : locations) {
                result.add(toLocationVO(location));
            }
        }
        return result;
    }

    @Override
    public List<VendorAttachmentVO> listAttachmentsInCompany(Long companyId, Long id) {
        Vendor entity = requireAccessible(companyId, id);
        return buildAttachments(entity.getCompanyId(),
                attachmentMapper.selectByVendorId(entity.getId(), MAX_ATTACHMENTS));
    }

    @Override
    public List<VendorContractVO> listContractsInCompany(Long companyId, Long id) {
        Vendor entity = requireAccessible(companyId, id);
        return buildContracts(entity.getCompanyId(),
                contractRefMapper.selectByVendorId(entity.getId(), MAX_CONTRACTS));
    }

    @Override
    public List<VendorAvailableActionVO> listAvailableActionsInCompany(Long companyId, Long id) {
        Vendor entity = requireAccessible(companyId, id);
        Set<String> stateActions = VendorStatusMachine.availableActions(entity.getStatus());
        Set<String> granted = resolveGrantedActionPermissions();

        List<VendorAvailableActionVO> result =
                new ArrayList<VendorAvailableActionVO>();
        for (String actionCode : ACTION_DISPLAY_ORDER) {
            String permissionCode = VendorPermissions.ofAction(actionCode);
            VendorAvailableActionVO vo = new VendorAvailableActionVO();
            vo.setActionCode(actionCode);
            vo.setActionName(VendorConstants.actionDescription(actionCode));
            vo.setPermissionCode(permissionCode);
            vo.setPermitted(permissionCode != null && granted.contains(permissionCode));

            if (!stateActions.contains(actionCode)) {
                vo.setEnabled(false);
                vo.setDisabledReason("当前状态（"
                        + VendorConstants.statusDescription(entity.getStatus())
                        + "）不允许该动作");
            } else if (!vo.isPermitted()) {
                vo.setEnabled(false);
                vo.setDisabledReason("没有该动作的操作权限");
            } else {
                applyCheckerResult(vo, entity, actionCode);
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    public VendorBlockerQueryVO getBlockersInCompany(Long companyId, Long id,
                                                              String actionCode) {
        if (!StringUtils.hasText(actionCode)) {
            throw new ServiceException("必须指定动作编码 actionCode");
        }
        String action = actionCode.trim();
        if (!VendorStatusMachine.isStatusAction(action)) {
            throw new ServiceException("不支持的服务商动作：" + action);
        }
        Vendor entity = requireAccessible(companyId, id);

        VendorBlockerQueryVO result = new VendorBlockerQueryVO();
        result.setProviderId(idToString(entity.getId()));
        result.setActionCode(action);
        result.setActionName(VendorConstants.actionDescription(action));
        result.setCheckerAvailable(actionCheckService.hasCheckerFor(action));

        boolean stateAllowed = VendorStatusMachine
                .availableActions(entity.getStatus()).contains(action);
        result.setStateAllowed(stateAllowed);
        if (!stateAllowed) {
            result.setCanExecute(false);
            return result;
        }

        List<VendorActionBlockerVO> blockers;
        try {
            blockers = actionCheckService.check(buildContext(entity, action));
        } catch (ServiceException ex) {
            // 检查器缺失或不可用：不能表现为「没有阻止项」，用一条 blocker 说明原因
            log.warn("服务商动作阻止项检查器不可用，按阻断降级: companyId={}, providerId={}, action={}",
                    companyId, id, action, ex);
            blockers = new ArrayList<VendorActionBlockerVO>();
            blockers.add(new VendorActionBlockerVO(
                    "CHECKER_UNAVAILABLE", truncate(ex.getMessage()), "GAD", null));
            result.setCheckerAvailable(false);
        }
        result.setBlockers(blockers);
        result.setCanExecute(blockers.isEmpty());
        return result;
    }

    @Override
    public VendorHistoryPageVO<VendorHistoryVO> pageOperationHistory(
            Long companyId, Long id, VendorHistoryPageQuery query) {
        Vendor entity = requireAccessible(companyId, id);
        VendorHistoryPageQuery pageQuery = query == null
                ? new VendorHistoryPageQuery() : query;

        long offset = pageQuery.resolveOffset();
        int limit = pageQuery.resolveLimit();

        List<VendorHistory> rows =
                historyMapper.selectPageByVendorId(entity.getId(), offset, limit);
        long total = historyMapper.countByVendorId(entity.getId());

        List<VendorHistoryVO> records = new ArrayList<VendorHistoryVO>();
        if (rows != null) {
            for (VendorHistory row : rows) {
                records.add(toOperationHistoryVO(row));
            }
        }
        return buildPage(records, total, pageQuery);
    }

    @Override
    public VendorHistoryPageVO<VendorHistoryVO> pageStatusHistory(
            Long companyId, Long id, VendorHistoryPageQuery query) {
        Vendor entity = requireAccessible(companyId, id);
        VendorHistoryPageQuery pageQuery = query == null
                ? new VendorHistoryPageQuery() : query;

        long offset = pageQuery.resolveOffset();
        int limit = pageQuery.resolveLimit();

        List<VendorStatusHistory> rows =
                statusHistoryMapper.selectPageByVendorId(entity.getId(), offset, limit);
        long total = statusHistoryMapper.countByVendorId(entity.getId());

        List<VendorHistoryVO> records = new ArrayList<VendorHistoryVO>();
        if (rows != null) {
            for (VendorStatusHistory row : rows) {
                records.add(toStatusHistoryVO(row));
            }
        }
        return buildPage(records, total, pageQuery);
    }

    // ------------------------------------------------------------ 可访问性

    /**
     * 主档可访问性校验：所有子资源接口的第一步。
     *
     * <p>先查子表再校验，等于允许「猜 ID 读别家公司的附件和历史」。
     */
    private Vendor requireAccessible(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("公司ID不能为空");
        }
        if (id == null) {
            throw new ServiceException("服务商ID不能为空");
        }
        VendorDataScope scope = resolveScope(companyId);
        Vendor entity = providerMapper.selectAccessibleById(id, scope);
        if (entity == null) {
            throw new ServiceException("服务商档案不存在或不属于当前公司");
        }
        return entity;
    }

    /**
     * 计算本次查询的公司范围。
     *
     * <p>companyId 只是「用户主动筛选」，不是权限来源：
     * 先取权限范围，再用筛选值收窄；不进范围就直接拒绝。
     */
    private VendorDataScope resolveScope(Long companyId) {
        DataPermissionGateway gateway = dataPermissionProvider.getIfAvailable();
        if (gateway == null) {
            // 权限网关未接入：只允许显式指定的那一个公司，绝不放大范围
            if (companyId == null) {
                throw new ServiceException("数据权限服务尚未接入，查询必须指定公司ID");
            }
            return VendorDataScope.of(Collections.singletonList(companyId));
        }

        VendorDataScope scope = gateway.getDataScope(currentUserId());
        if (scope == null) {
            throw new ServiceException("数据权限服务未返回公司范围，拒绝访问");
        }

        if (companyId != null) {
            if (!scope.isAllCompanies() && !scope.getAllowedCompanyIds().contains(companyId)) {
                throw new ServiceException("无权访问该公司服务商档案");
            }
            return VendorDataScope.of(Collections.singletonList(companyId));
        }

        if (scope.isEmpty()) {
            throw new ServiceException("当前用户没有服务商档案数据权限");
        }
        return scope;
    }

    // ------------------------------------------------------------ 外部模块补全

    /**
     * 供应商最新信息。单次调用，不随合同/附件数量增长。
     *
     * <p>失败一律降级成「最新数据不可用」，因为档案里的快照列本来就是自洽的，
     * 详情没有必要因为供应商模块抖动而 500。
     */
    private VendorSupplierVO buildSupplier(Vendor entity) {
        VendorSupplierVO vo = new VendorSupplierVO();
        vo.setSupplierId(idToString(entity.getSupplierId()));

        if (entity.getSupplierId() == null) {
            vo.setLatestDataAvailable(false);
            vo.setLatestUnavailableReason("档案没有关联供应商");
            return vo;
        }

        SupplierGateway gateway = supplierProvider.getIfAvailable();
        if (gateway == null) {
            vo.setLatestDataAvailable(false);
            vo.setLatestUnavailableReason("供应商模块接口尚未接入，仅显示建档快照");
            return vo;
        }

        SupplierSnapshot snapshot;
        try {
            snapshot = gateway.getSupplier(entity.getCompanyId(), entity.getSupplierId());
        } catch (RuntimeException ex) {
            log.warn("供应商最新信息查询失败，降级为建档快照: companyId={}, supplierId={}",
                    entity.getCompanyId(), entity.getSupplierId(), ex);
            vo.setLatestDataAvailable(false);
            vo.setLatestUnavailableReason(truncate("供应商模块查询失败：" + ex.getMessage()));
            return vo;
        }
        if (snapshot == null) {
            vo.setLatestDataAvailable(false);
            vo.setLatestUnavailableReason("供应商不存在、不属于当前公司或已停用");
            return vo;
        }

        vo.setSupplierCode(snapshot.getSupplierCode());
        vo.setSupplierName(snapshot.getSupplierName());
        vo.setSupplierStatus(snapshot.isActive() ? "ACTIVE" : "INACTIVE");
        vo.setLatestDataAvailable(true);
        return vo;
    }

    /**
     * 附件 + 预览可用性。
     *
     * <p>文件模块不可用时 `previewAvailable` 全部为 false，而不是当成 true：
     * 前端据此决定「预览」按钮是否可点，判错方向会直接让人点出一个 403。
     */
    private List<VendorAttachmentVO> buildAttachments(
            Long companyId, List<VendorAttachment> entities) {
        List<VendorAttachmentVO> result = new ArrayList<VendorAttachmentVO>();
        if (entities == null || entities.isEmpty()) {
            return result;
        }

        List<Long> fileIds = new ArrayList<Long>(entities.size());
        for (VendorAttachment entity : entities) {
            if (entity.getFileId() != null) {
                fileIds.add(entity.getFileId());
            }
        }

        Set<Long> previewable = resolvePreviewableFileIds(companyId, fileIds);
        for (VendorAttachment entity : entities) {
            VendorAttachmentVO vo = toAttachmentVO(entity);
            vo.setPreviewAvailable(entity.getFileId() != null
                    && previewable.contains(entity.getFileId()));
            result.add(vo);
        }
        return result;
    }

    private Set<Long> resolvePreviewableFileIds(Long companyId, List<Long> fileIds) {
        if (fileIds.isEmpty()) {
            return Collections.emptySet();
        }
        VendorFileGateway gateway = fileProvider.getIfAvailable();
        if (gateway == null) {
            return Collections.emptySet();
        }
        try {
            Set<Long> previewable = gateway.getPreviewableFileIds(companyId, fileIds);
            return previewable == null ? Collections.<Long>emptySet() : previewable;
        } catch (RuntimeException ex) {
            log.warn("附件可预览文件查询失败，预览标记降级为不可预览: companyId={}, fileCount={}",
                    companyId, fileIds.size(), ex);
            return Collections.emptySet();
        }
    }

    /**
     * 合同引用 + 最新状态。
     *
     * <p>只发<b>一次</b>批量请求（本库合同只有一套主档，没有模块维度）。
     * 合同模块不可用时退回快照值并标记 `latestStatusAvailable=false`，
     * 绝不把「查不到」显示成「合同不存在／已终止」。
     */
    private List<VendorContractVO> buildContracts(
            Long companyId, List<VendorContractRef> entities) {
        List<VendorContractVO> result = new ArrayList<VendorContractVO>();
        if (entities == null || entities.isEmpty()) {
            return result;
        }

        List<Long> contractIds = new ArrayList<Long>(entities.size());
        for (VendorContractRef entity : entities) {
            if (entity.getContractId() != null) {
                contractIds.add(entity.getContractId());
            }
        }

        Map<Long, String> latestStatuses = Collections.emptyMap();
        String unavailableReason = null;
        if (!contractIds.isEmpty()) {
            ContractStatusGateway gateway = contractProvider.getIfAvailable();
            if (gateway == null) {
                unavailableReason = "合同模块接口尚未接入，仅显示快照状态";
            } else {
                try {
                    Map<Long, String> loaded = gateway.getLatestStatuses(companyId, contractIds);
                    latestStatuses = loaded == null ? Collections.<Long, String>emptyMap() : loaded;
                } catch (RuntimeException ex) {
                    log.warn("合同最新状态查询失败，降级为快照状态: companyId={}, contractCount={}",
                            companyId, contractIds.size(), ex);
                    unavailableReason = truncate("合同模块查询失败：" + ex.getMessage());
                }
            }
        }

        for (VendorContractRef entity : entities) {
            VendorContractVO vo = new VendorContractVO();
            vo.setId(idToString(entity.getId()));
            vo.setContractId(idToString(entity.getContractId()));
            vo.setContractNo(entity.getContractNoSnapshot());
            vo.setContractName(entity.getContractNameSnapshot());
            vo.setContractStatusSnapshot(entity.getContractStatusSnapshot());
            vo.setRelationStatus(entity.getRelationStatus());
            vo.setContractStartDate(formatDate(entity.getContractStartDate()));
            vo.setContractEndDate(formatDate(entity.getContractEndDate()));
            vo.setSnapshotAt(formatDateTime(entity.getSnapshotAt()));

            String latest = entity.getContractId() == null
                    ? null : latestStatuses.get(entity.getContractId());
            if (latest != null) {
                vo.setContractStatus(latest);
                vo.setLatestStatusAvailable(true);
            } else {
                vo.setContractStatus(entity.getContractStatusSnapshot());
                vo.setLatestStatusAvailable(false);
                vo.setLatestUnavailableReason(unavailableReason != null
                        ? unavailableReason : "合同模块未返回该合同的最新状态");
            }
            result.add(vo);
        }
        return result;
    }

    // ------------------------------------------------------------ 动作与权限

    private void applyCheckerResult(VendorAvailableActionVO vo,
                                    Vendor entity,
                                    String actionCode) {
        try {
            List<VendorActionBlockerVO> blockers =
                    actionCheckService.check(buildContext(entity, actionCode));
            if (blockers.isEmpty()) {
                vo.setEnabled(true);
                return;
            }
            vo.setEnabled(false);
            vo.setDisabledReason(blockers.size() == 1
                    ? blockers.get(0).getMessage()
                    : blockers.get(0).getMessage() + " 等 " + blockers.size() + " 项阻止原因");
        } catch (ServiceException ex) {
            // 关闭动作在没有检查器时会被 fail-closed 拒绝，这里如实显示原因
            log.warn("服务商动作检查器校验失败，动作按不可用降级: providerId={}, actionCode={}",
                    entity.getId(), actionCode, ex);
            vo.setEnabled(false);
            vo.setDisabledReason(truncate(ex.getMessage()));
        }
    }

    private VendorActionContext buildContext(Vendor entity, String actionCode) {
        String targetStatus;
        try {
            targetStatus = VendorStatusMachine.targetStatus(entity.getStatus(), actionCode);
        } catch (ServiceException ex) {
            targetStatus = null;
        }
        return new VendorActionContext(
                entity.getId(),
                entity.getCompanyId(),
                entity.getProviderNo(),
                entity.getStatus(),
                targetStatus,
                actionCode);
    }

    /**
     * 当前用户已授予的动作权限码。
     *
     * <p>优先问平台权限网关；没有实现时退到 SecurityContext 的 authorities
     * （RuoYi 的 LoginUser 把权限串放这里，`@ss.hasPermi` 也读它）。
     * 两条路都拿不到 → 空集合 → 所有动作 permitted=false。
     *
     * <p>这是<b>只读展示</b>路径：真正执行时由 Controller 的 @PreAuthorize 与
     * 动作服务各自再校验一次，不依赖这里的结果。
     */
    private Set<String> resolveGrantedActionPermissions() {
        Long userId = currentUserId();
        VendorActionPermissionGateway gateway = actionPermissionProvider.getIfAvailable();
        if (gateway != null) {
            try {
                Set<String> granted = gateway.grantedActionPermissions(userId);
                return granted == null ? Collections.<String>emptySet() : granted;
            } catch (RuntimeException ex) {
                log.warn("服务商动作权限网关查询失败，权限集合降级为空: userId={}", userId, ex);
                return Collections.emptySet();
            }
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Collections.emptySet();
        }
        Set<String> granted = new LinkedHashSet<String>();
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (authority != null && authority.getAuthority() != null) {
                granted.add(authority.getAuthority());
            }
        }
        return granted;
    }

    // ------------------------------------------------------------ 分页组装

    private VendorHistoryPageVO<VendorHistoryVO> buildPage(
            List<VendorHistoryVO> records, long total, VendorHistoryPageQuery query) {
        VendorHistoryPageVO<VendorHistoryVO> page =
                new VendorHistoryPageVO<VendorHistoryVO>();
        page.setRecords(records);
        page.setTotal(total);
        page.setPageNum(query.resolvePageNum());
        page.setPageSize(query.resolveLimit());
        return page;
    }

    private VendorHistoryVO toOperationHistoryVO(VendorHistory entity) {
        VendorHistoryVO vo = new VendorHistoryVO();
        vo.setId(idToString(entity.getId()));
        vo.setRecordType("OPERATION");
        vo.setActionCode(entity.getOperationCode());
        vo.setActionName(VendorConstants.actionDescription(entity.getOperationCode()));
        vo.setDescription(entity.getOperationDescription());
        vo.setBeforeData(entity.getBeforeSnapshot());
        vo.setAfterData(entity.getAfterSnapshot());
        // 本表没有 reason 列；原因在状态历史里，不在这里编一个空值或拼一段假话
        vo.setReason(null);
        vo.setOperatorId(idToString(entity.getOperatorId()));
        vo.setOperatorName(entity.getOperatorNameSnapshot());
        vo.setOperatedAt(formatDateTime(entity.getOperatedAt()));
        return vo;
    }

    private VendorHistoryVO toStatusHistoryVO(VendorStatusHistory entity) {
        VendorHistoryVO vo = new VendorHistoryVO();
        vo.setId(idToString(entity.getId()));
        vo.setRecordType("STATUS");
        vo.setActionCode(entity.getActionCode());
        vo.setActionName(VendorConstants.actionDescription(entity.getActionCode()));
        vo.setDescription(VendorConstants.statusDescription(entity.getFromStatus())
                + " → " + VendorConstants.statusDescription(entity.getToStatus()));
        vo.setFromStatus(entity.getFromStatus());
        vo.setToStatus(entity.getToStatus());
        vo.setBeforeVersion(entity.getBeforeVersion());
        vo.setAfterVersion(entity.getAfterVersion());
        vo.setReason(entity.getReason());
        vo.setOperatorId(idToString(entity.getOperatorId()));
        vo.setOperatorName(entity.getOperatorNameSnapshot());
        vo.setOperatedAt(formatDateTime(entity.getOperatedAt()));
        return vo;
    }

    // ------------------------------------------------------------ 脱敏

    /**
     * 敏感字段脱敏：网关缺失或未授权时脱敏，不返回明文。
     *
     * <p>范围：税号、供应商联系人姓名/手机、服务电话、联系邮箱。
     * 只有明确授权才返回原值，`sensitiveMasked=true` 时前端应提示「无权限查看完整信息」。
     */
    private void applySensitiveMask(VendorDetailVO vo) {
        DataPermissionGateway gateway = dataPermissionProvider.getIfAvailable();
        boolean canReadSensitive = gateway != null && gateway.canReadSensitiveFields(currentUserId());
        if (canReadSensitive) {
            vo.setSensitiveMasked(Boolean.FALSE);
            return;
        }
        vo.setSupplierTaxNo(maskMiddle(vo.getSupplierTaxNo(), 4, 4));
        vo.setSupplierContactMobile(maskMiddle(vo.getSupplierContactMobile(), 3, 4));
        vo.setSupplierContactName(maskName(vo.getSupplierContactName()));
        vo.setServicePhone(maskMiddle(vo.getServicePhone(), 3, 4));
        vo.setContactEmail(maskEmail(vo.getContactEmail()));
        vo.setSensitiveMasked(Boolean.TRUE);
    }

    private String maskMiddle(String value, int keepHead, int keepTail) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        String text = value.trim();
        if (text.length() <= keepHead + keepTail) {
            return "****";
        }
        return text.substring(0, keepHead)
                + "****"
                + text.substring(text.length() - keepTail);
    }

    private String maskName(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        String text = value.trim();
        if (text.length() <= 1) {
            return "**";
        }
        return text.substring(0, 1) + "**";
    }

    private String maskEmail(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        String text = value.trim();
        int at = text.indexOf('@');
        if (at <= 0) {
            return maskMiddle(text, 1, 1);
        }
        String local = text.substring(0, at);
        String domain = text.substring(at);
        if (local.length() <= 1) {
            return "***" + domain;
        }
        return local.substring(0, 1) + "***" + domain;
    }

    // ------------------------------------------------------------ 映射

    private VendorListVO toListVO(Vendor entity) {
        VendorListVO vo = new VendorListVO();
        vo.setId(idToString(entity.getId()));
        vo.setProviderNo(entity.getProviderNo());
        vo.setCompanyId(idToString(entity.getCompanyId()));
        vo.setSupplierId(idToString(entity.getSupplierId()));
        vo.setSupplierCode(entity.getSupplierCodeSnapshot());
        vo.setSupplierName(entity.getSupplierNameSnapshot());
        vo.setProviderName(entity.getProviderName());
        vo.setCategoryId(idToString(entity.getCategoryId()));
        vo.setCategoryCode(entity.getCategoryCodeSnapshot());
        vo.setCategoryName(entity.getCategoryNameSnapshot());
        vo.setServicePhone(entity.getServicePhone());
        vo.setStatus(entity.getStatus());
        vo.setStatusDescription(VendorConstants.statusDescription(entity.getStatus()));
        vo.setVersion(entity.getVersionNo());
        vo.setCreatedAt(formatDateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(formatDateTime(entity.getUpdatedAt()));
        return vo;
    }

    private VendorLocationVO toLocationVO(VendorLocation entity) {
        VendorLocationVO vo = new VendorLocationVO();
        vo.setId(idToString(entity.getId()));
        vo.setLocationId(idToString(entity.getLocationId()));
        vo.setLocationCode(entity.getLocationCodeSnapshot());
        vo.setLocationName(entity.getLocationNameSnapshot());
        vo.setLocationPath(entity.getLocationPathSnapshot());
        vo.setPrimary(Integer.valueOf(1).equals(entity.getIsPrimary()));
        vo.setSortOrder(entity.getSortOrder());
        return vo;
    }

    private VendorAttachmentVO toAttachmentVO(VendorAttachment entity) {
        VendorAttachmentVO vo = new VendorAttachmentVO();
        vo.setId(idToString(entity.getId()));
        vo.setFileId(idToString(entity.getFileId()));
        vo.setFileName(entity.getFileNameSnapshot());
        vo.setFileCategory(entity.getFileCategory());
        vo.setFileDescription(entity.getFileDescription());
        vo.setSortOrder(entity.getSortOrder());
        return vo;
    }

    // ------------------------------------------------------------ 基础

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= REASON_MAX_LENGTH
                ? value : value.substring(0, REASON_MAX_LENGTH) + "…";
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private Long currentUserId() {
        try {
            return SecurityUtils.getUserId();
        } catch (Exception ex) {
            log.warn("VendorQueryServiceImpl 获取当前登录用户ID失败，按未登录处理", ex);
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
        return value == null ? null : value.toString();
    }
}
