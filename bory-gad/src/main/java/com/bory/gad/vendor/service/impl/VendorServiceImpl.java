package com.bory.gad.vendor.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.vendor.constants.VendorConstants;
import com.bory.gad.vendor.domain.Vendor;
import com.bory.gad.vendor.domain.VendorAttachment;
import com.bory.gad.vendor.domain.VendorCategory;
import com.bory.gad.vendor.domain.VendorIdempotency;
import com.bory.gad.vendor.domain.VendorLocation;
import com.bory.gad.vendor.dto.VendorAttachmentInput;
import com.bory.gad.vendor.dto.VendorCreateRequest;
import com.bory.gad.vendor.dto.VendorUpdateRequest;
import com.bory.gad.vendor.gateway.DataPermissionGateway;
import com.bory.gad.vendor.gateway.VendorFileGateway;
import com.bory.gad.vendor.gateway.VendorFileSnapshot;
import com.bory.gad.vendor.gateway.VendorLocationGateway;
import com.bory.gad.vendor.gateway.VendorLocationSnapshot;
import com.bory.gad.vendor.gateway.VendorNoGenerator;
import com.bory.gad.vendor.gateway.SupplierContactSnapshot;
import com.bory.gad.vendor.gateway.SupplierGateway;
import com.bory.gad.vendor.gateway.SupplierSnapshot;
import com.bory.gad.vendor.mapper.VendorCategoryMapper;
import com.bory.gad.vendor.mapper.VendorIdempotencyMapper;
import com.bory.gad.vendor.mapper.VendorMapper;
import com.bory.gad.vendor.service.IVendorService;
import com.bory.gad.vendor.service.VendorDataScope;
import com.bory.gad.vendor.service.VendorRequestFingerprint;
import com.bory.gad.vendor.service.VendorWriteMeta;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 服务商写服务：参数校验 + 远程预校验 + 幂等入口。
 *
 * <p>与 {@link VendorTxService} 的分工是本类最重要的设计：
 * <b>所有远程调用都在事务开启之前完成</b>，事务里只有本地 SQL。
 * 这样即使供应商/地点/文件接口慢，也不会占着数据库连接和行锁。
 *
 * <p>三条不可妥协的规则：
 * <ol>
 *   <li>公司范围由 {@link DataPermissionGateway} 决定，请求里的 companyId 只用来「收窄」，
 *       不在范围内直接拒绝；网关没实现时写操作一律 fail-closed；</li>
 *   <li>供应商名称、税号、联系人、地点名称、文件名一律取外部模块返回值，
 *       客户端传的快照字段不采信；</li>
 *   <li>幂等键必填。同键同内容返回原结果，同键不同内容拒绝，同键并发只有一个能提交。</li>
 * </ol>
 */
@Service
public class VendorServiceImpl implements IVendorService {

    private static final String BUSINESS_TYPE_FILE = "GAD_SERVICE_PROVIDER";

    /** 分类编码上限，与 DDL 的 category_code VARCHAR(40) 对齐。 */
    private static final int CATEGORY_CODE_MAX_LENGTH = 40;

    private static final int BATCH_SORT_STEP = 10;

    private final VendorMapper providerMapper;

    private final VendorCategoryMapper categoryMapper;

    private final VendorIdempotencyMapper idempotencyMapper;

    private final VendorTxService txService;

    private final ObjectProvider<SupplierGateway> supplierProvider;

    private final ObjectProvider<VendorLocationGateway> locationProvider;

    private final ObjectProvider<VendorFileGateway> fileProvider;

    private final ObjectProvider<VendorNoGenerator> noGeneratorProvider;

    private final ObjectProvider<DataPermissionGateway> dataPermissionProvider;

    public VendorServiceImpl(VendorMapper providerMapper,
                                        VendorCategoryMapper categoryMapper,
                                        VendorIdempotencyMapper idempotencyMapper,
                                        VendorTxService txService,
                                        ObjectProvider<SupplierGateway> supplierProvider,
                                        ObjectProvider<VendorLocationGateway> locationProvider,
                                        ObjectProvider<VendorFileGateway> fileProvider,
                                        ObjectProvider<VendorNoGenerator> noGeneratorProvider,
                                        ObjectProvider<DataPermissionGateway> dataPermissionProvider) {
        this.providerMapper = providerMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyMapper = idempotencyMapper;
        this.txService = txService;
        this.supplierProvider = supplierProvider;
        this.locationProvider = locationProvider;
        this.fileProvider = fileProvider;
        this.noGeneratorProvider = noGeneratorProvider;
        this.dataPermissionProvider = dataPermissionProvider;
    }

    @Override
    public String createInCompany(VendorCreateRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ServiceException("新建请求不能为空");
        }
        String key = requireIdempotencyKey(idempotencyKey);
        Long companyId = requireId(request.getCompanyId(), "公司ID");
        Long operatorId = currentOperatorId();
        LocalDateTime now = LocalDateTime.now();

        assertCompanyWritable(companyId);

        Long supplierId = requireId(request.getSupplierId(), "供应商ID");
        String providerName = requireText(request.getProviderName(), "服务商名称",
                VendorConstants.PROVIDER_NAME_MAX_LENGTH);
        String categoryCode = requireText(request.getCategoryCode(), "服务商分类",
                CATEGORY_CODE_MAX_LENGTH);

        SupplierSnapshot supplier = requireSupplier(companyId, supplierId);
        SupplierContactSnapshot contact = resolveContact(companyId, supplierId,
                request.getSupplierContactId());
        VendorCategory category = requireCategory(companyId, categoryCode);

        List<VendorLocation> locations = buildLocations(companyId,
                request.getServiceLocationIds(), request.getPrimaryLocationId(), operatorId, now);
        List<VendorAttachment> attachments = buildAttachments(companyId,
                request.getAttachments(), operatorId, now);

        Vendor entity = buildCreateEntity(companyId, supplier, contact, category,
                request, operatorId, now);

        String fingerprint = fingerprint(Arrays.asList(
                "CREATE",
                String.valueOf(companyId),
                String.valueOf(supplierId),
                providerName,
                categoryCode,
                idToString(request.getSupplierContactId()),
                request.getServicePhone(),
                request.getContactEmail(),
                request.getServiceScopeDescription(),
                request.getDescription(),
                locationFingerprint(locations),
                attachmentFingerprint(attachments)));

        String businessType = VendorWriteMeta.BUSINESS_CREATE;
        String replay = findReplayedResult(businessType, key, fingerprint);
        if (replay != null) {
            return replay;
        }

        VendorWriteMeta meta = new VendorWriteMeta(
                businessType, key, fingerprint, operatorId);
        try {
            return txService.create(entity, locations, attachments, meta);
        } catch (DuplicateKeyException ex) {
            // 并发同键：另一个请求抢先提交了，回读它的结果；不是幂等冲突就继续抛
            String concurrentReplay = findReplayedResult(businessType, key, fingerprint);
            if (concurrentReplay != null) {
                return concurrentReplay;
            }
            throw new ServiceException("服务商编号或供应商档案重复，请刷新后重试");
        }
    }

    @Override
    public void updateInCompany(Long id, VendorUpdateRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ServiceException("修改请求不能为空");
        }
        Long providerId = requireId(id, "服务商ID");
        String key = requireIdempotencyKey(idempotencyKey);
        if (request.getVersion() == null) {
            throw new ServiceException("缺少版本号，请刷新后重试");
        }
        Long companyId = requireId(request.getCompanyId(), "公司ID");
        Long operatorId = currentOperatorId();
        LocalDateTime now = LocalDateTime.now();

        VendorDataScope scope = assertCompanyWritable(companyId);

        Vendor current = providerMapper.selectAccessibleById(providerId, scope);
        if (current == null) {
            throw new ServiceException("服务商档案不存在或不属于当前公司");
        }
        if (!companyId.equals(current.getCompanyId())) {
            throw new ServiceException("不允许跨公司修改服务商档案");
        }
        if (!VendorConstants.canUpdate(current.getStatus())) {
            throw new ServiceException("当前状态（"
                    + VendorConstants.statusDescription(current.getStatus())
                    + "）不允许修改基础资料");
        }
        if (!request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("服务商档案已被他人修改，请刷新后重试");
        }

        Long supplierId = current.getSupplierId();
        // 只为确认供应商仍可用：快照列不允许在编辑里漂移，重新同步要走专门动作
        requireSupplier(companyId, supplierId);
        SupplierContactSnapshot contact = resolveContact(companyId, supplierId,
                request.getSupplierContactId());

        String providerName = requireText(request.getProviderName(), "服务商名称",
                VendorConstants.PROVIDER_NAME_MAX_LENGTH);

        List<VendorLocation> locations = buildLocations(companyId,
                request.getServiceLocationIds(), request.getPrimaryLocationId(), operatorId, now);
        // null 表示「本次不改动附件」，空列表表示「清空」
        List<VendorAttachment> attachments = buildAttachments(companyId,
                request.getAttachments(), operatorId, now);

        String fingerprint = fingerprint(Arrays.asList(
                "UPDATE",
                String.valueOf(providerId),
                String.valueOf(request.getVersion()),
                String.valueOf(companyId),
                String.valueOf(supplierId),
                providerName,
                idToString(request.getSupplierContactId()),
                request.getServicePhone(),
                request.getContactEmail(),
                request.getServiceScopeDescription(),
                request.getDescription(),
                locationFingerprint(locations),
                attachmentFingerprint(attachments)));

        String businessType = VendorWriteMeta.BUSINESS_UPDATE;
        if (findReplayedResult(businessType, key, fingerprint) != null) {
            return;
        }

        Vendor updateEntity = new Vendor();
        updateEntity.setId(providerId);
        updateEntity.setProviderName(providerName);
        // 分类在修改里不可变更，但 SQL 会写入 category_* 三列（NOT NULL），
        // 必须带上当前值，否则会把分类清成 NULL 直接报 1048
        updateEntity.setCategoryId(current.getCategoryId());
        updateEntity.setCategoryCodeSnapshot(current.getCategoryCodeSnapshot());
        updateEntity.setCategoryNameSnapshot(current.getCategoryNameSnapshot());
        updateEntity.setSupplierContactId(request.getSupplierContactId());
        if (contact != null) {
            updateEntity.setSupplierContactNameSnapshot(contact.getContactName());
            updateEntity.setSupplierContactMobileSnapshot(contact.getMobile());
        }
        updateEntity.setServicePhone(trimToNull(request.getServicePhone(),
                VendorConstants.SERVICE_PHONE_MAX_LENGTH, "服务电话"));
        updateEntity.setContactEmail(trimToNull(request.getContactEmail(),
                VendorConstants.CONTACT_EMAIL_MAX_LENGTH, "联系邮箱"));
        updateEntity.setServiceScopeDescription(trimToNull(request.getServiceScopeDescription(),
                VendorConstants.SERVICE_SCOPE_MAX_LENGTH, "服务范围说明"));
        updateEntity.setDescription(trimToNull(request.getDescription(),
                VendorConstants.DESCRIPTION_MAX_LENGTH, "档案说明"));
        updateEntity.setUpdatedBy(operatorId);
        updateEntity.setUpdatedAt(now);

        VendorWriteMeta meta = new VendorWriteMeta(
                businessType, key, fingerprint, operatorId);
        try {
            txService.update(current, updateEntity, locations, attachments, scope,
                    request.getVersion(), meta);
        } catch (DuplicateKeyException ex) {
            if (findReplayedResult(businessType, key, fingerprint) != null) {
                return;
            }
            throw new ServiceException("服务区域或附件重复，请检查后重试");
        }
    }

    // ------------------------------------------------------------ 权限

    /**
     * 校验当前用户可在该公司下写。
     *
     * <p>与查询不同：查询在网关缺失时允许「只查显式那一个公司」，
     * 写入则一律拒绝——写操作无法事后纠错，不能靠猜。
     */
    private VendorDataScope assertCompanyWritable(Long companyId) {
        DataPermissionGateway gateway = dataPermissionProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("数据权限服务尚未接入，暂不允许新建或修改服务商档案");
        }
        VendorDataScope scope = gateway.getDataScope(currentOperatorId());
        if (scope == null) {
            throw new ServiceException("数据权限服务未返回公司范围，拒绝写入");
        }
        if (!scope.isAllCompanies() && !scope.getAllowedCompanyIds().contains(companyId)) {
            throw new ServiceException("无权在该公司下维护服务商档案");
        }
        return scope;
    }

    // ------------------------------------------------------------ 外部校验

    private SupplierSnapshot requireSupplier(Long companyId, Long supplierId) {
        SupplierGateway gateway = supplierProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("供应商模块接口尚未接入，暂不能新建或修改服务商档案");
        }
        SupplierSnapshot supplier = gateway.getSupplier(companyId, supplierId);
        if (supplier == null || !supplier.isActive()) {
            throw new ServiceException("供应商不存在、不属于当前公司或已停用");
        }
        if (!StringUtils.hasText(supplier.getSupplierCode())
                || !StringUtils.hasText(supplier.getSupplierName())) {
            throw new ServiceException("供应商返回的编号或名称为空，拒绝写入快照");
        }
        return supplier;
    }

    private SupplierContactSnapshot resolveContact(Long companyId, Long supplierId, Long contactId) {
        if (contactId == null) {
            return null;
        }
        SupplierGateway gateway = supplierProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("供应商模块接口尚未接入，无法校验联系人");
        }
        SupplierContactSnapshot contact = gateway.getContact(companyId, supplierId, contactId);
        if (contact == null || !contact.isActive()) {
            throw new ServiceException("供应商联系人不存在或已停用");
        }
        return contact;
    }

    private VendorCategory requireCategory(Long companyId, String categoryCode) {
        VendorCategory category =
                categoryMapper.selectEnabledByCode(companyId, categoryCode);
        if (category == null) {
            throw new ServiceException("服务商分类不存在、已停用或不属于当前公司：" + categoryCode);
        }
        return category;
    }

    private List<VendorLocation> buildLocations(Long companyId,
                                                            List<Long> locationIds,
                                                            Long primaryLocationId,
                                                            Long operatorId,
                                                            LocalDateTime now) {
        if (locationIds == null) {
            // null = 本次不改动服务区域；空列表 = 清空。两者语义不同，不能合并
            if (primaryLocationId != null) {
                throw new ServiceException("指定了主要服务地点，但服务区域列表为空");
            }
            return null;
        }
        if (locationIds.isEmpty()) {
            if (primaryLocationId != null) {
                throw new ServiceException("指定了主要服务地点，但服务区域列表为空");
            }
            return new ArrayList<VendorLocation>();
        }

        Set<Long> distinct = new HashSet<Long>(locationIds);
        if (distinct.size() != locationIds.size()) {
            throw new ServiceException("服务区域存在重复地点");
        }
        for (Long locationId : locationIds) {
            requireId(locationId, "地点ID");
        }
        if (primaryLocationId != null && !distinct.contains(primaryLocationId)) {
            throw new ServiceException("主要服务地点不在服务区域列表中");
        }

        VendorLocationGateway gateway = locationProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("地点模块接口尚未接入，暂不能维护服务区域");
        }
        List<VendorLocationSnapshot> snapshots = gateway.listLocations(companyId, locationIds);
        if (snapshots == null || snapshots.size() != locationIds.size()) {
            throw new ServiceException("部分服务地点不存在、已停用或不属于当前公司");
        }

        Long effectivePrimary = primaryLocationId;
        if (effectivePrimary == null && locationIds.size() == 1) {
            effectivePrimary = locationIds.get(0);
        }

        List<VendorLocation> entities = new ArrayList<VendorLocation>();
        int index = 0;
        for (VendorLocationSnapshot snapshot : snapshots) {
            if (!snapshot.isActive()) {
                throw new ServiceException("服务地点已停用：" + snapshot.getLocationId());
            }
            if (!StringUtils.hasText(snapshot.getLocationName())) {
                throw new ServiceException("地点名称为空，拒绝写入快照：" + snapshot.getLocationId());
            }
            VendorLocation entity = new VendorLocation();
            entity.setId(IdWorker.getId());
            entity.setLocationId(snapshot.getLocationId());
            entity.setLocationCodeSnapshot(snapshot.getLocationCode());
            entity.setLocationNameSnapshot(snapshot.getLocationName());
            entity.setLocationPathSnapshot(snapshot.getLocationPath());
            entity.setIsPrimary(snapshot.getLocationId().equals(effectivePrimary) ? 1 : 0);
            entity.setSortOrder(index * BATCH_SORT_STEP);
            entity.setCreatedBy(operatorId);
            entity.setCreatedAt(now);
            entities.add(entity);
            index++;
        }
        return entities;
    }

    private List<VendorAttachment> buildAttachments(Long companyId,
                                                                 List<VendorAttachmentInput> inputs,
                                                                 Long operatorId,
                                                                 LocalDateTime now) {
        if (inputs == null) {
            return null;
        }
        if (inputs.isEmpty()) {
            return new ArrayList<VendorAttachment>();
        }

        List<Long> fileIds = new ArrayList<Long>(inputs.size());
        Set<Long> distinct = new HashSet<Long>();
        for (VendorAttachmentInput input : inputs) {
            if (input == null) {
                throw new ServiceException("附件项不能为空");
            }
            Long fileId = requireId(input.getFileId(), "文件ID");
            if (!distinct.add(fileId)) {
                throw new ServiceException("附件存在重复文件：" + fileId);
            }
            if (!StringUtils.hasText(input.getFileCategory())) {
                throw new ServiceException("附件必须指定分类：" + fileId);
            }
            fileIds.add(fileId);
        }

        VendorFileGateway gateway = fileProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("文件服务尚未接入，暂不能维护附件");
        }
        List<VendorFileSnapshot> snapshots =
                gateway.validateFiles(companyId, fileIds, BUSINESS_TYPE_FILE);
        if (snapshots == null || snapshots.size() != fileIds.size()) {
            throw new ServiceException("部分附件不存在、已删除或无权绑定");
        }

        List<VendorAttachment> entities =
                new ArrayList<VendorAttachment>();
        int index = 0;
        for (VendorAttachmentInput input : inputs) {
            VendorFileSnapshot snapshot = findFile(snapshots, input.getFileId());
            if (snapshot == null || !snapshot.isAvailable()) {
                throw new ServiceException("附件不可绑定：" + input.getFileId());
            }
            if (!StringUtils.hasText(snapshot.getFileName())) {
                throw new ServiceException("文件名为空，拒绝写入快照：" + input.getFileId());
            }
            VendorAttachment entity = new VendorAttachment();
            entity.setId(IdWorker.getId());
            entity.setFileId(input.getFileId());
            entity.setFileNameSnapshot(snapshot.getFileName());
            entity.setFileCategory(input.getFileCategory().trim());
            entity.setFileDescription(trimToNull(input.getFileDescription(), 500, "附件说明"));
            entity.setSortOrder(input.getSortOrder() == null
                    ? index * BATCH_SORT_STEP : input.getSortOrder());
            entity.setCreatedBy(operatorId);
            entity.setCreatedAt(now);
            entities.add(entity);
            index++;
        }
        return entities;
    }

    private VendorFileSnapshot findFile(List<VendorFileSnapshot> snapshots, Long fileId) {
        for (VendorFileSnapshot snapshot : snapshots) {
            if (fileId.equals(snapshot.getFileId())) {
                return snapshot;
            }
        }
        return null;
    }

    // ------------------------------------------------------------ 组装

    private Vendor buildCreateEntity(Long companyId,
                                                 SupplierSnapshot supplier,
                                                 SupplierContactSnapshot contact,
                                                 VendorCategory category,
                                                 VendorCreateRequest request,
                                                 Long operatorId,
                                                 LocalDateTime now) {
        Vendor entity = new Vendor();
        entity.setId(IdWorker.getId());
        entity.setProviderNo(resolveVendorNo(companyId));
        entity.setCompanyId(companyId);
        entity.setSupplierId(supplier.getSupplierId());
        entity.setSupplierCodeSnapshot(supplier.getSupplierCode());
        entity.setSupplierNameSnapshot(supplier.getSupplierName());
        entity.setSupplierTaxNoSnapshot(supplier.getTaxNo());
        if (contact != null) {
            entity.setSupplierContactId(contact.getContactId());
            entity.setSupplierContactNameSnapshot(contact.getContactName());
            entity.setSupplierContactMobileSnapshot(contact.getMobile());
        }
        entity.setProviderName(request.getProviderName().trim());
        entity.setCategoryId(category.getId());
        entity.setCategoryCodeSnapshot(category.getCategoryCode());
        entity.setCategoryNameSnapshot(category.getCategoryName());
        entity.setServicePhone(trimToNull(request.getServicePhone(),
                VendorConstants.SERVICE_PHONE_MAX_LENGTH, "服务电话"));
        entity.setContactEmail(trimToNull(request.getContactEmail(),
                VendorConstants.CONTACT_EMAIL_MAX_LENGTH, "联系邮箱"));
        entity.setServiceScopeDescription(trimToNull(request.getServiceScopeDescription(),
                VendorConstants.SERVICE_SCOPE_MAX_LENGTH, "服务范围说明"));
        entity.setDescription(trimToNull(request.getDescription(),
                VendorConstants.DESCRIPTION_MAX_LENGTH, "档案说明"));
        // 状态口径：常量类规定 D-5 裁决前不在业务里写 DRAFT，建档直接 ACTIVE。
        // DDL 的默认值仍是 DRAFT，因此这里必须显式赋值，不能依赖默认值。
        entity.setStatus(VendorConstants.STATUS_ACTIVE);
        entity.setStatusReason("新建档案");
        entity.setStatusChangedAt(now);
        entity.setVersionNo(0);
        entity.setCreatedBy(operatorId);
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operatorId);
        entity.setUpdatedAt(now);
        entity.setDelFlag("0");
        return entity;
    }

    /**
     * 编号：优先统一编码服务；没有实现时退化为 SP + 雪花 ID。
     *
     * <p>退化编号满足「唯一 + 永不复用 + 不超长」，但没有业务可读性，
     * 落地说明里必须写清，不能让业务以为它是按公司流水。
     */
    private String resolveVendorNo(Long companyId) {
        VendorNoGenerator generator = noGeneratorProvider.getIfAvailable();
        if (generator != null) {
            String number = generator.nextNumber(companyId);
            if (!StringUtils.hasText(number)) {
                throw new ServiceException("编号生成服务返回空值");
            }
            return number;
        }
        return VendorConstants.PROVIDER_NO_PREFIX + "-" + IdWorker.getId();
    }

    private String fingerprint(List<String> parts) {
        return VendorRequestFingerprint.of(parts);
    }

    private String locationFingerprint(List<VendorLocation> locations) {
        if (locations == null) {
            return "UNCHANGED";
        }
        if (locations.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (VendorLocation location : locations) {
            builder.append(location.getLocationId())
                    .append(':').append(location.getIsPrimary())
                    .append(':').append(location.getSortOrder())
                    .append('|');
        }
        return builder.toString();
    }

    private String attachmentFingerprint(List<VendorAttachment> attachments) {
        if (attachments == null) {
            return "UNCHANGED";
        }
        if (attachments.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (VendorAttachment attachment : attachments) {
            builder.append(attachment.getFileId())
                    .append(':').append(attachment.getFileCategory())
                    .append(':').append(attachment.getSortOrder())
                    .append('|');
        }
        return builder.toString();
    }

    // ------------------------------------------------------------ 幂等

    /**
     * @return 已成功处理过同键同内容请求时返回原结果 ID；同键不同内容直接抛冲突
     */
    private String findReplayedResult(String businessType, String key, String fingerprint) {
        VendorIdempotency existing =
                idempotencyMapper.selectByBusinessKey(businessType, key);
        if (existing == null) {
            return null;
        }
        if (existing.getRequestFingerprint() != null
                && existing.getRequestFingerprint().equals(fingerprint)) {
            return existing.getResultId() == null ? null : String.valueOf(existing.getResultId());
        }
        throw new ServiceException("同一幂等键已用于不同的请求内容，请刷新页面后重试");
    }

    // ------------------------------------------------------------ 基础

    private String requireIdempotencyKey(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("缺少幂等键（Idempotency-Key），请重新打开页面后提交");
        }
        String trimmed = value.trim();
        if (trimmed.length() > 100) {
            throw new ServiceException("幂等键超长，最多 100 字符");
        }
        return trimmed;
    }

    private Long requireId(Long value, String fieldName) {
        if (value == null || value <= 0L) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return value;
    }

    private String requireText(String value, String fieldName, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(fieldName + "不能为空");
        }
        String trimmed = value.trim();
        if (maxLength > 0 && trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private String trimToNull(String value, int maxLength, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private Long currentOperatorId() {
        try {
            Long userId = SecurityUtils.getUserId();
            if (userId == null) {
                throw new ServiceException("无法确定当前操作人");
            }
            return userId;
        } catch (ServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ServiceException("无法确定当前操作人");
        }
    }

    private String idToString(Long id) {
        return id == null ? null : String.valueOf(id);
    }
}
