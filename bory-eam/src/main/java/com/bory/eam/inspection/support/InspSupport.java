package com.bory.eam.inspection.support;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.eam.inspection.constants.InspConstants;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 统一巡检引擎公共支撑：枚举归一、JSON 校验/序列化、时间解析与标志位校验。 */
@Component
public class InspSupport {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ObjectMapper objectMapper;

    public InspSupport(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ObjectMapper mapper() {
        return objectMapper;
    }

    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("JSON 序列化失败");
        }
    }

    public String normalizeJson(String value, String fieldName) {
        return normalizeJson(value, fieldName, 65535);
    }

    public String normalizeJson(String value, String fieldName, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
        }
        try {
            JsonNode node = objectMapper.readTree(trimmed);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
            return trimmed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    public String requireJson(String value, String fieldName) {
        String normalized = normalizeJson(value, fieldName);
        if (normalized == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return normalized;
    }

    public JsonNode readJson(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return objectMapper.readTree(value);
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    public String normalizeEnum(String value, Set<String> allowed, String fieldName, String defaultValue) {
        if (!StringUtils.hasText(value)) {
            if (defaultValue != null) {
                return defaultValue;
            }
            throw new ServiceException(fieldName + "不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw new ServiceException(fieldName + "取值不合法：" + value);
        }
        return normalized;
    }

    public String requireEnum(String value, Set<String> allowed, String fieldName) {
        return normalizeEnum(value, allowed, fieldName, null);
    }

    public String upper(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    public String text(String value, String fieldName, int maxLength) {
        return ValueFormats.trimToNull(value, maxLength, fieldName);
    }

    public String requireText(String value, String fieldName, int maxLength) {
        return ValueFormats.requireText(value, fieldName, maxLength);
    }

    public Integer flag(Integer value, String fieldName) {
        if (value == null) {
            return 0;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(fieldName + "只能为 0 或 1");
        }
        return value;
    }

    public Integer flag(Integer value, Integer defaultValue, String fieldName) {
        return value == null ? defaultValue : flag(value, fieldName);
    }

    public LocalDateTime parseDateTime(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return LocalDateTime.parse(trimmed, DATE_TIME);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed);
            } catch (DateTimeParseException ex) {
                throw new ServiceException(fieldName + "格式不正确，应为 yyyy-MM-dd HH:mm:ss");
            }
        }
    }

    public LocalDate parseDate(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new ServiceException(fieldName + "格式不正确，应为 yyyy-MM-dd");
        }
    }

    public long pageNo(Integer pageNum) {
        return pageNum == null || pageNum <= 0 ? 1L : pageNum;
    }

    public long pageSize(Integer pageSize) {
        return pageSize == null || pageSize <= 0 ? 10L : Math.min(pageSize, 200L);
    }

    public String firstNonBlank(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    public List<String> stringList(JsonNode arrayNode) {
        return arrayNode != null && arrayNode.isArray()
                ? java.util.stream.StreamSupport.stream(arrayNode.spliterator(), false)
                .map(JsonNode::asText).toList()
                : List.of();
    }

    public Map<String, Object> mapOf(Object... pairs) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return map;
    }

    public void requireCondition(boolean condition, String message) {
        if (!condition) {
            throw new ServiceException(message);
        }
    }

    public void requireDomain(String domain) {
        normalizeEnum(domain, InspConstants.DOMAINS, "业务域", null);
    }
}
