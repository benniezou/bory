package com.bory.gad.vendor.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorConstants;
import com.bory.gad.vendor.domain.Vendor;
import com.bory.gad.vendor.domain.VendorAttachment;
import com.bory.gad.vendor.domain.VendorCategory;
import com.bory.gad.vendor.domain.VendorHistory;
import com.bory.gad.vendor.domain.VendorIdempotency;
import com.bory.gad.vendor.domain.VendorLocation;
import com.bory.gad.vendor.mapper.VendorAttachmentMapper;
import com.bory.gad.vendor.mapper.VendorCategoryMapper;
import com.bory.gad.vendor.mapper.VendorHistoryMapper;
import com.bory.gad.vendor.mapper.VendorIdempotencyMapper;
import com.bory.gad.vendor.mapper.VendorLocationMapper;
import com.bory.gad.vendor.mapper.VendorMapper;
import com.bory.gad.vendor.service.VendorDataScope;
import com.bory.gad.vendor.service.VendorWriteMeta;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务商写操作的**纯本地事务**执行器。
 *
 * <p>为什么单独成一个 Bean：Spring 的 {@code @Transactional} 靠代理生效，
 * 同一个类里 {@code create()} 调 {@code this.createInTransaction()} 是自调用，
 * 代理被绕过、事务不生效——代码看起来有注解，实际一行都没回滚。
 * 拆成两个 Bean 是唯一稳妥的写法。
 *
 * <p>职责边界（很窄，故意很窄）：
 * <ul>
 *   <li>只写 GAD 本地 5 张表 + 幂等表；</li>
 *   <li><b>不调用</b>供应商、地点、文件任何远程接口——远程调用必须发生在事务开启之前，
 *       否则一次慢查询就把数据库连接和行锁一起拖住；</li>
 *   <li>不做业务校验（校验在应用服务里，且必须已经完成）。</li>
 * </ul>
 *
 * <p>失败语义：抛出任何异常都整体回滚，包括幂等记录。也就是说
 * 「业务失败后重试」是允许的——幂等键没有被占住。
 */
@Service
public class VendorTxService {

    private final VendorMapper providerMapper;

    private final VendorLocationMapper locationMapper;

    private final VendorAttachmentMapper attachmentMapper;

    private final VendorHistoryMapper historyMapper;

    private final VendorIdempotencyMapper idempotencyMapper;

    private final VendorCategoryMapper categoryMapper;

    public VendorTxService(VendorMapper providerMapper,
                                       VendorLocationMapper locationMapper,
                                       VendorAttachmentMapper attachmentMapper,
                                       VendorHistoryMapper historyMapper,
                                       VendorIdempotencyMapper idempotencyMapper,
                                       VendorCategoryMapper categoryMapper) {
        this.providerMapper = providerMapper;
        this.locationMapper = locationMapper;
        this.attachmentMapper = attachmentMapper;
        this.historyMapper = historyMapper;
        this.idempotencyMapper = idempotencyMapper;
        this.categoryMapper = categoryMapper;
    }

    /**
     * 新建：幂等记录 → 主档 → 地点 → 附件 → 操作历史，同一个事务。
     *
     * @param entity      已填好全部非空列的主档（id、providerNo 由调用方生成）
     * @param locations   可为 null 或空（空表示不设服务区域）
     * @param attachments 可为 null 或空
     * @return 新档案 ID（String）
     */
    @Transactional(rollbackFor = Exception.class)
    public String create(Vendor entity,
                         List<VendorLocation> locations,
                         List<VendorAttachment> attachments,
                         VendorWriteMeta meta) {
        lockUsableCategory(entity.getCompanyId(), entity.getCategoryId());
        insertIdempotencyRecord(meta, entity.getId());

        int inserted = providerMapper.insert(entity);
        if (inserted != 1) {
            throw new ServiceException("服务商档案写入失败");
        }

        insertLocations(entity.getId(), locations);
        insertAttachments(entity.getId(), attachments);

        appendHistory(entity.getId(),
                VendorConstants.OPERATION_CREATED,
                "新建行政服务商档案",
                null,
                buildSnapshot(entity, locations, attachments),
                meta);

        return String.valueOf(entity.getId());
    }

    /**
     * 修改：幂等记录 → 主档条件更新 → 替换关联 → 操作历史，同一个事务。
     *
     * <p>顺序不能变：主档更新返回 0 行必须立刻中止，
     * 绝不能先删旧关联再发现版本冲突（那会把旧数据搞丢）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Vendor current,
                       Vendor updateEntity,
                       List<VendorLocation> locations,
                       List<VendorAttachment> attachments,
                       VendorDataScope scope,
                       Integer expectedVersion,
                       VendorWriteMeta meta) {
        // 用 current 的公司：updateEntity 不含 company_id（身份字段不参与更新），传实体会拿到 null
        lockUsableCategory(current.getCompanyId(), updateEntity.getCategoryId());
        insertIdempotencyRecord(meta, current.getId());

        int affected = providerMapper.updateBaseInfoWithVersion(
                updateEntity, expectedVersion, current.getStatus(), scope);
        if (affected != 1) {
            // 0 行无法区分「被他人改过」和「状态已变」，统一按冲突处理，让前端重新加载
            throw new ServiceException("服务商档案已被他人修改或状态已变化，请刷新后重试");
        }

        if (locations != null) {
            locationMapper.deleteByVendorId(current.getId());
            insertLocations(current.getId(), locations);
        }
        if (attachments != null) {
            attachmentMapper.deleteByVendorId(current.getId());
            insertAttachments(current.getId(), attachments);
        }

        appendHistory(current.getId(),
                VendorConstants.OPERATION_UPDATED,
                "修改行政服务商档案",
                buildSnapshot(current, null, null),
                buildSnapshot(updateEntity, locations, attachments),
                meta);
    }

    // ------------------------------------------------------------ 内部

    /**
     * 服务商写入前的分类校验（GAD-BE-04.4.8.9 §11）。
     *
     * <p>为什么必须在事务内再查一次：应用服务在外面已经校验过「分类可用」，
     * 但从那次查询到这次插入之间，另一个事务完全可以把分类停用。
     * 这里用 `SELECT ... FOR UPDATE` 锁住分类行，与「停用分类」
     * （同样先锁该行）互斥，才是真的校验。
     *
     * <p>不加行锁的版本看起来也「校验了」，但那是 TOCTOU：
     * 检查时可用，写入时已停用，档案里就留下一条指向停用分类的引用。
     */
    private void lockUsableCategory(Long companyId, Long categoryId) {
        if (categoryId == null) {
            throw new ServiceException("服务商分类不能为空");
        }
        if (companyId == null) {
            throw new ServiceException("公司ID不能为空，无法校验分类归属");
        }
        VendorCategory category =
                categoryMapper.selectUsableForUpdate(companyId, categoryId);
        if (category == null) {
            throw new ServiceException("服务商分类不存在或不属于当前公司：" + categoryId);
        }
        if (!Integer.valueOf(1).equals(category.getEnabled())) {
            throw new ServiceException("服务商分类已停用，不能引用：" + category.getCategoryName());
        }
    }

    private void insertIdempotencyRecord(VendorWriteMeta meta, Long resultId) {
        VendorIdempotency record = new VendorIdempotency();
        record.setId(IdWorker.getId());
        record.setBusinessType(meta.getBusinessType());
        record.setIdempotencyKey(meta.getIdempotencyKey());
        record.setRequestFingerprint(meta.getRequestFingerprint());
        record.setResultId(resultId);
        record.setCreatedAt(LocalDateTime.now());
        // 唯一键 (business_type, idempotency_key) 冲突时抛 DuplicateKeyException，
        // 由应用服务在外层识别为「重复提交」，这里不做捕获：事务必须整体回滚
        idempotencyMapper.insert(record);
    }

    private void insertLocations(Long providerId, List<VendorLocation> locations) {
        if (locations == null || locations.isEmpty()) {
            return;
        }
        for (VendorLocation location : locations) {
            location.setVendorId(providerId);
        }
        int inserted = locationMapper.batchInsert(locations);
        if (inserted != locations.size()) {
            throw new ServiceException("服务区域写入数量不一致，事务回滚");
        }
    }

    private void insertAttachments(Long providerId, List<VendorAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        for (VendorAttachment attachment : attachments) {
            attachment.setVendorId(providerId);
        }
        int inserted = attachmentMapper.batchInsert(attachments);
        if (inserted != attachments.size()) {
            throw new ServiceException("附件关联写入数量不一致，事务回滚");
        }
    }

    private void appendHistory(Long providerId,
                               String operationCode,
                               String description,
                               String beforeSnapshot,
                               String afterSnapshot,
                               VendorWriteMeta meta) {
        VendorHistory history = new VendorHistory();
        history.setId(IdWorker.getId());
        history.setVendorId(providerId);
        history.setOperationType(operationCode);
        history.setOperationCode(operationCode);
        history.setOperationDescription(description);
        history.setBeforeSnapshot(beforeSnapshot);
        history.setAfterSnapshot(afterSnapshot);
        history.setIdempotencyKey(meta.getIdempotencyKey());
        history.setOperatorId(meta.getOperatorId());
        history.setOperatedAt(LocalDateTime.now());
        historyMapper.insertRecord(history);
    }

    /**
     * 审计快照：**只写白名单字段**。
     *
     * <p>严禁直接序列化实体——那会把税号、联系人手机号明文写进 JSON 列，
     * 而历史表是最容易被导出和被审计的地方。
     */
    private String buildSnapshot(Vendor entity,
                                 List<VendorLocation> locations,
                                 List<VendorAttachment> attachments) {
        StringBuilder json = new StringBuilder(256);
        json.append('{');
        appendField(json, "id", entity.getId() == null ? null : String.valueOf(entity.getId()));
        appendField(json, "providerNo", entity.getProviderNo());
        appendField(json, "providerName", entity.getProviderName());
        appendField(json, "categoryCode", entity.getCategoryCodeSnapshot());
        appendField(json, "categoryName", entity.getCategoryNameSnapshot());
        appendField(json, "status", entity.getStatus());
        appendField(json, "versionNo", entity.getVersionNo() == null
                ? null : String.valueOf(entity.getVersionNo()));
        appendField(json, "servicePhone", maskPhone(entity.getServicePhone()));
        appendField(json, "contactEmail", maskEmail(entity.getContactEmail()));
        appendField(json, "supplierContactId", entity.getSupplierContactId() == null
                ? null : String.valueOf(entity.getSupplierContactId()));
        appendField(json, "locationIds", joinLocationIds(locations));
        appendField(json, "attachmentFileIds", joinAttachmentFileIds(attachments));
        json.append('}');
        return json.toString();
    }

    private String joinLocationIds(List<VendorLocation> locations) {
        if (locations == null || locations.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < locations.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(locations.get(i).getLocationId());
        }
        return builder.toString();
    }

    private String joinAttachmentFileIds(List<VendorAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < attachments.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(attachments.get(i).getFileId());
        }
        return builder.toString();
    }

    /**
     * 手机号脱敏：保留前 3 位与后 4 位。
     *
     * <p>历史表是最容易被导出做审计的库表，明文手机号属于个人信息。
     * 展示需要的只是「能不能认出是同一个人」，128****1234 足够，
     * 完整号码仍可通过供应商模块按权限反查。
     */
    private String maskPhone(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return text;
        }
        if (text.length() >= 8) {
            return text.substring(0, 3) + "****" + text.substring(text.length() - 4);
        }
        if (text.length() >= 3) {
            return text.charAt(0) + "***" + text.charAt(text.length() - 1);
        }
        return "***";
    }

    /**
     * 邮箱脱敏：本地部分只留首字母，域名保留。
     *
     * <p>保留域名是为了仍能判断「是客户企业邮箱还是私人邮箱」，这是审计关心的事实；
     * 本地部分的每一位都是个人信息，全部隐去。
     */
    private String maskEmail(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return text;
        }
        int at = text.indexOf('@');
        if (at <= 0 || at == text.length() - 1) {
            return maskPhone(text);
        }
        return text.charAt(0) + "***" + text.substring(at);
    }

    private void appendField(StringBuilder json, String name, String value) {
        if (json.charAt(json.length() - 1) != '{') {
            json.append(',');
        }
        json.append('"').append(name).append("\":");
        if (value == null) {
            json.append("null");
            return;
        }
        json.append('"').append(escapeJson(value)).append('"');
    }

    private String escapeJson(String value) {
        StringBuilder builder = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"':
                    builder.append("\\\"");
                    break;
                case '\\':
                    builder.append("\\\\");
                    break;
                case '\n':
                    builder.append("\\n");
                    break;
                case '\r':
                    builder.append("\\r");
                    break;
                case '\t':
                    builder.append("\\t");
                    break;
                default:
                    if (ch < 0x20) {
                        builder.append(String.format("\\u%04x", (int) ch));
                    } else {
                        builder.append(ch);
                    }
            }
        }
        return builder.toString();
    }
}
