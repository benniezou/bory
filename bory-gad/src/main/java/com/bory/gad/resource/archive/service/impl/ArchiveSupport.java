package com.bory.gad.resource.archive.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceAttributeValue;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceSource;
import com.bory.gad.resource.archive.dto.ResourceAttributeValueRequest;
import com.bory.gad.resource.archive.dto.ResourceSourceRequest;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 办公资源档案/批次/转换公共支撑：JSON 校验与序列化、枚举归一、快照装配与指纹编码。
 */
final class ArchiveSupport {

    private static final Logger log = LoggerFactory.getLogger(ArchiveSupport.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final int FIELD_TYPE_MAX_LEN = 24;

    private ArchiveSupport() {
    }

    // ------------------------------------------------------------ 基础

    static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    static String upperOrNull(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }

    static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        if (StringUtils.hasText(second)) {
            return second.trim();
        }
        return null;
    }

    static String date(LocalDate value) {
        return value == null ? null : DATE.format(value);
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static String normalizeRequired(String value, List<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static String normalizeOptional(String value, List<String> allowed, String label, String defaultValue) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return defaultValue;
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static void checkOptionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    // ------------------------------------------------------------ JSON

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    static String normalizeJsonOrNull(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        try {
            var node = MAPPER.readTree(trimmed);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
            return trimmed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    /** 解析分类允许形态 JSON；不可解析时返回 null（不阻断建档）。 */
    static List<String> parseModesOrNull(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            List<String> parsed = MAPPER.readValue(json, STRING_LIST);
            if (parsed == null) {
                return null;
            }
            List<String> normalized = new ArrayList<>();
            for (String item : parsed) {
                String value = upperOrNull(item);
                if (value != null) {
                    normalized.add(value);
                }
            }
            return normalized;
        } catch (JacksonException ex) {
            log.warn("分类允许形态配置非合法 JSON，按无配置处理: jsonLength={}", json.length(), ex);
            return null;
        }
    }

    // ------------------------------------------------------------ 动态属性 / 来源

    static List<ResourceAttributeValue> normalizeAttributes(List<ResourceAttributeValueRequest> requests) {
        List<ResourceAttributeValue> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        LinkedHashSet<String> codes = new LinkedHashSet<>();
        for (ResourceAttributeValueRequest request : requests) {
            if (request == null) {
                throw new ServiceException("动态属性值不能为空");
            }
            String fieldCode = ValueFormats.requireText(request.getFieldCode(), "属性编码",
                    ResourceArchiveConstants.FIELD_CODE_MAX_LEN);
            if (!codes.add(fieldCode)) {
                throw new ServiceException("动态属性编码重复：" + fieldCode);
            }
            String fieldType = ValueFormats.requireText(request.getFieldType(), "属性类型", FIELD_TYPE_MAX_LEN);
            Integer valueBoolean = request.getValueBoolean();
            if (valueBoolean != null && valueBoolean != 0 && valueBoolean != 1) {
                throw new ServiceException("布尔属性值只能为 0 或 1");
            }
            ResourceAttributeValue value = new ResourceAttributeValue();
            value.setFieldCode(fieldCode);
            value.setFieldType(fieldType);
            value.setValueText(trimToNull(request.getValueText()));
            value.setValueNumber(request.getValueNumber());
            value.setValueDate(request.getValueDate());
            value.setValueDatetime(request.getValueDatetime());
            value.setValueBoolean(valueBoolean);
            value.setValueJson(normalizeJsonOrNull(request.getValueJson(), "属性 JSON 值"));
            value.setDefinitionSnapshot(normalizeJsonOrNull(request.getDefinitionSnapshot(), "属性定义快照"));
            result.add(value);
        }
        return result;
    }

    static List<ResourceSource> normalizeSources(List<ResourceSourceRequest> requests, Long companyId) {
        List<ResourceSource> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        for (ResourceSourceRequest request : requests) {
            if (request == null) {
                throw new ServiceException("来源记录不能为空");
            }
            String sourceType = normalizeRequired(request.getSourceType(),
                    ResourceArchiveConstants.SOURCE_TYPES, "来源类型");
            checkOptionalId(request.getSourceBusinessId(), "来源业务ID");
            checkOptionalId(request.getSourceLineId(), "来源业务明细ID");
            checkOptionalId(request.getSupplierId(), "供应商ID");
            BigDecimal originalQty = request.getOriginalQty();
            if (originalQty != null && originalQty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("取得数量必须大于 0");
            }
            BigDecimal acquisitionPrice = request.getAcquisitionPrice() == null ? null
                    : ValueFormats.requireNotNegative(request.getAcquisitionPrice(), "取得单价");
            ResourceSource source = new ResourceSource();
            source.setCompanyId(companyId);
            source.setSourceType(sourceType);
            source.setSourceBusinessId(request.getSourceBusinessId());
            source.setSourceLineId(request.getSourceLineId());
            source.setSourceDocumentNo(ValueFormats.trimToNull(request.getSourceDocumentNo(),
                    ResourceArchiveConstants.DOCUMENT_NO_MAX_LEN, "来源单据编号"));
            source.setSupplierId(request.getSupplierId());
            source.setSourceSystem(ValueFormats.trimToNull(request.getSourceSystem(),
                    ResourceArchiveConstants.SYSTEM_MAX_LEN, "原系统"));
            source.setSourceRecordKey(ValueFormats.trimToNull(request.getSourceRecordKey(),
                    ResourceArchiveConstants.RECORD_KEY_MAX_LEN, "原系统记录标识"));
            source.setOriginalQty(originalQty);
            source.setAcquisitionPrice(acquisitionPrice);
            source.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(),
                    ResourceArchiveConstants.CURRENCY_MAX_LEN, "币种"));
            source.setSourceSnapshot(normalizeJsonOrNull(request.getSourceSnapshot(), "来源快照"));
            result.add(source);
        }
        return result;
    }

    // ------------------------------------------------------------ 指纹编码

    static String listFingerprint(List<String> items) {
        if (items == null) {
            return "NULL";
        }
        StringBuilder builder = new StringBuilder();
        builder.append(items.size()).append('[');
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            String part = items.get(i);
            builder.append(part == null ? "" : part).append(';');
        }
        builder.append(']');
        return builder.toString();
    }

    static String attributesFingerprint(List<ResourceAttributeValue> values) {
        List<String> items = new ArrayList<>();
        for (ResourceAttributeValue value : values) {
            items.add(String.join("|",
                    str(value.getFieldCode()), str(value.getFieldType()), str(value.getValueText()),
                    str(ValueFormats.decimal(value.getValueNumber())), str(value.getValueDate()),
                    str(value.getValueDatetime()), str(value.getValueBoolean()),
                    str(value.getValueJson()), str(value.getDefinitionSnapshot())));
        }
        return listFingerprint(items);
    }

    static String sourcesFingerprint(List<ResourceSource> sources) {
        List<String> items = new ArrayList<>();
        for (ResourceSource source : sources) {
            items.add(String.join("|",
                    str(source.getSourceType()), str(source.getSourceBusinessId()),
                    str(source.getSourceLineId()), str(source.getSourceDocumentNo()),
                    str(source.getSupplierId()), str(source.getSourceSystem()),
                    str(source.getSourceRecordKey()), str(ValueFormats.decimal(source.getOriginalQty())),
                    str(ValueFormats.decimal(source.getAcquisitionPrice())), str(source.getCurrencyCode()),
                    str(source.getSourceSnapshot())));
        }
        return listFingerprint(items);
    }

    // ------------------------------------------------------------ 批次

    static ResourceBatch initialBatch(String resourceCode, BigDecimal totalQty, String unitCode) {
        ResourceBatch batch = new ResourceBatch();
        String code = resourceCode == null ? "" : resourceCode;
        String suffix = "-B001";
        String batchNo = code + suffix;
        if (batchNo.length() > ResourceArchiveConstants.BATCH_NO_MAX_LEN) {
            batchNo = code.substring(0, ResourceArchiveConstants.BATCH_NO_MAX_LEN - suffix.length()) + suffix;
        }
        batch.setBatchNo(batchNo);
        batch.setTotalQty(totalQty);
        batch.setAvailableQty(totalQty);
        batch.setAssignedQty(BigDecimal.ZERO);
        batch.setBorrowedQty(BigDecimal.ZERO);
        batch.setMaintenanceQty(BigDecimal.ZERO);
        batch.setScrappedQty(BigDecimal.ZERO);
        batch.setUnitCode(unitCode == null ? "" : unitCode);
        batch.setVersionNo(0L);
        return batch;
    }

    // ------------------------------------------------------------ 快照

    static ResourceArchive copyForSnapshot(ResourceArchive source) {
        ResourceArchive copy = new ResourceArchive();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCategoryId(source.getCategoryId());
        copy.setResourceCode(source.getResourceCode());
        copy.setResourceName(source.getResourceName());
        copy.setManagementMode(source.getManagementMode());
        copy.setBrand(source.getBrand());
        copy.setModel(source.getModel());
        copy.setSpecification(source.getSpecification());
        copy.setSerialNo(source.getSerialNo());
        copy.setAssetCardId(source.getAssetCardId());
        copy.setAssetCardNo(source.getAssetCardNo());
        copy.setAcquisitionType(source.getAcquisitionType());
        copy.setAcquisitionDate(source.getAcquisitionDate());
        copy.setWarrantyStart(source.getWarrantyStart());
        copy.setWarrantyEnd(source.getWarrantyEnd());
        copy.setUsefulLifeMonths(source.getUsefulLifeMonths());
        copy.setQuantity(source.getQuantity());
        copy.setUnitCode(source.getUnitCode());
        copy.setStatus(source.getStatus());
        copy.setAssignmentStatus(source.getAssignmentStatus());
        copy.setCurrentLocationId(source.getCurrentLocationId());
        copy.setCurrentUseLocationId(source.getCurrentUseLocationId());
        copy.setManagerDeptId(source.getManagerDeptId());
        copy.setManagerEmployeeId(source.getManagerEmployeeId());
        copy.setOwnershipStatus(source.getOwnershipStatus());
        copy.setSourceBatchId(source.getSourceBatchId());
        copy.setVersionNo(source.getVersionNo());
        copy.setDescription(source.getDescription());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedBy(source.getUpdatedBy());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static String resourceSnapshot(ResourceArchive resource, List<ResourceAttributeValue> attributes) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", resource.getCompanyId());
        snapshot.put("categoryId", resource.getCategoryId());
        snapshot.put("resourceCode", resource.getResourceCode());
        snapshot.put("resourceName", resource.getResourceName());
        snapshot.put("managementMode", resource.getManagementMode());
        snapshot.put("brand", resource.getBrand());
        snapshot.put("model", resource.getModel());
        snapshot.put("specification", resource.getSpecification());
        snapshot.put("serialNo", resource.getSerialNo());
        snapshot.put("assetCardId", resource.getAssetCardId());
        snapshot.put("assetCardNo", resource.getAssetCardNo());
        snapshot.put("acquisitionType", resource.getAcquisitionType());
        snapshot.put("acquisitionDate", date(resource.getAcquisitionDate()));
        snapshot.put("warrantyStart", date(resource.getWarrantyStart()));
        snapshot.put("warrantyEnd", date(resource.getWarrantyEnd()));
        snapshot.put("usefulLifeMonths", resource.getUsefulLifeMonths());
        snapshot.put("quantity", ValueFormats.decimal(resource.getQuantity()));
        snapshot.put("unitCode", resource.getUnitCode());
        snapshot.put("status", resource.getStatus());
        snapshot.put("assignmentStatus", resource.getAssignmentStatus());
        snapshot.put("currentLocationId", resource.getCurrentLocationId());
        snapshot.put("currentUseLocationId", resource.getCurrentUseLocationId());
        snapshot.put("managerDeptId", resource.getManagerDeptId());
        snapshot.put("managerEmployeeId", resource.getManagerEmployeeId());
        snapshot.put("ownershipStatus", resource.getOwnershipStatus());
        snapshot.put("sourceBatchId", resource.getSourceBatchId());
        snapshot.put("versionNo", resource.getVersionNo());
        snapshot.put("description", resource.getDescription());
        snapshot.put("remark", resource.getRemark());
        if (attributes != null) {
            List<Map<String, Object>> items = new ArrayList<>();
            for (ResourceAttributeValue value : attributes) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("fieldCode", value.getFieldCode());
                item.put("fieldType", value.getFieldType());
                item.put("valueText", value.getValueText());
                item.put("valueNumber", ValueFormats.decimal(value.getValueNumber()));
                item.put("valueDate", date(value.getValueDate()));
                item.put("valueDatetime", ValueFormats.dateTime(value.getValueDatetime()));
                item.put("valueBoolean", value.getValueBoolean());
                item.put("valueJson", value.getValueJson());
                item.put("definitionSnapshot", value.getDefinitionSnapshot());
                items.add(item);
            }
            snapshot.put("attributeValues", items);
        }
        return toJson(snapshot);
    }
}
