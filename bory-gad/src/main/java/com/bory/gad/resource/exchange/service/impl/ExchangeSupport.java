package com.bory.gad.resource.exchange.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GAD-03.4 导入导出与查询方案公共支撑：JSON 校验与解析、枚举归一、指纹编码与发布快照装配。
 */
final class ExchangeSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private ExchangeSupport() {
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

    static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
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

    static int normalizeFlag(Integer value, int defaultValue, String fieldName) {
        if (value == null) {
            return defaultValue;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(fieldName + "只能为 0 或 1");
        }
        return value;
    }

    // ------------------------------------------------------------ JSON

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    static String requireJson(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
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

    static Map<String, Object> parseJsonObject(String json, String fieldName) {
        String trimmed = trimToNull(json);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        try {
            Map<String, Object> parsed = MAPPER.readValue(trimmed, MAP_TYPE);
            if (parsed == null) {
                throw new ServiceException(fieldName + "必须是合法的 JSON 对象");
            }
            return parsed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON 对象");
        }
    }

    // ------------------------------------------------------------ JSON 字段提取

    static String mapText(Map<String, Object> data, String key, String label) {
        Object value = data.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Map || value instanceof Collection) {
            throw new ServiceException(label + "格式不正确");
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    static Long mapLong(Map<String, Object> data, String key, String label) {
        Object value = data.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            try {
                return Long.parseLong(trimmed);
            } catch (NumberFormatException ex) {
                throw new ServiceException(label + "格式不正确");
            }
        }
        throw new ServiceException(label + "格式不正确");
    }

    static BigDecimal mapDecimal(Map<String, Object> data, String key, String label) {
        Object value = data.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            try {
                return new BigDecimal(number.toString());
            } catch (NumberFormatException ex) {
                throw new ServiceException(label + "格式不正确");
            }
        }
        if (value instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            try {
                return new BigDecimal(trimmed);
            } catch (NumberFormatException ex) {
                throw new ServiceException(label + "格式不正确");
            }
        }
        throw new ServiceException(label + "格式不正确");
    }

    static void putIfPresent(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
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

    // ------------------------------------------------------------ 批次与快照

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

    static String resourceSnapshot(ResourceArchive resource) {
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
        snapshot.put("acquisitionType", resource.getAcquisitionType());
        snapshot.put("quantity", ValueFormats.decimal(resource.getQuantity()));
        snapshot.put("unitCode", resource.getUnitCode());
        snapshot.put("status", resource.getStatus());
        snapshot.put("ownershipStatus", resource.getOwnershipStatus());
        snapshot.put("managerDeptId", resource.getManagerDeptId());
        snapshot.put("versionNo", resource.getVersionNo());
        snapshot.put("description", resource.getDescription());
        snapshot.put("remark", resource.getRemark());
        return toJson(snapshot);
    }

    static List<String> lineFingerprintParts(List<?> lines) {
        List<String> parts = new ArrayList<>();
        if (lines == null) {
            return parts;
        }
        for (Object item : lines) {
            parts.add(str(item));
        }
        return parts;
    }
}
