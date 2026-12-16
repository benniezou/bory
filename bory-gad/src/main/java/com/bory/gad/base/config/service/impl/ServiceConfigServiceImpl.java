package com.bory.gad.base.config.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.config.constants.ConfigConstants;
import com.bory.gad.base.config.domain.ServiceConfig;
import com.bory.gad.base.config.domain.ServiceConfigHistory;
import com.bory.gad.base.config.dto.ServiceConfigQuery;
import com.bory.gad.base.config.dto.ServiceConfigUpsertRequest;
import com.bory.gad.base.config.mapper.ServiceConfigHistoryMapper;
import com.bory.gad.base.config.mapper.ServiceConfigMapper;
import com.bory.gad.base.config.service.IServiceConfigService;
import com.bory.gad.base.config.vo.ServiceConfigHistoryVO;
import com.bory.gad.base.config.vo.ServiceConfigVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 行政服务配置编排（GAD-01.09）。
 *
 * <p>同一公司下 (config_group, config_key) 唯一；每次修改递增 version_no 并写一条历史快照；启用/停用仅切换 is_enabled 并记状态日志。
 *
 * <p>已知缺口（待主会话登记）：
 * <ol>
 *   <li>启用/停用不写 gad_service_config_history（版本仅随值变更递增），仅记 gad_status_log。</li>
 *   <li>resolveValue 仅按公司维度取值，不含工厂级覆盖。</li>
 * </ol>
 */
@Service
public class ServiceConfigServiceImpl implements IServiceConfigService {

    private static final String BIZ = ServiceConfigTxService.BIZ;

    private final ServiceConfigTxService txService;

    private final ServiceConfigMapper configMapper;

    private final ServiceConfigHistoryMapper historyMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ServiceConfigServiceImpl(ServiceConfigTxService txService, ServiceConfigMapper configMapper,
                                    ServiceConfigHistoryMapper historyMapper, IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.configMapper = configMapper;
        this.historyMapper = historyMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ServiceConfigVO> page(ServiceConfigQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ServiceConfig> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ServiceConfig>lambdaQuery()
                .eq(ServiceConfig::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getConfigGroup()), ServiceConfig::getConfigGroup,
                        trim(query.getConfigGroup()))
                .like(StringUtils.hasText(query.getConfigKey()), ServiceConfig::getConfigKey,
                        trim(query.getConfigKey()))
                .eq(query.getIsEnabled() != null, ServiceConfig::getIsEnabled, query.getIsEnabled())
                .orderByDesc(ServiceConfig::getCreatedAt)
                .orderByDesc(ServiceConfig::getId);
        IPage<ServiceConfig> source = configMapper.selectPage(page, wrapper);
        Page<ServiceConfigVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ServiceConfigVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(require(company, id));
    }

    @Override
    public List<ServiceConfigHistoryVO> history(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        require(company, id);
        return historyMapper.selectList(Wrappers.<ServiceConfigHistory>lambdaQuery()
                        .eq(ServiceConfigHistory::getCompanyId, company)
                        .eq(ServiceConfigHistory::getConfigId, id)
                        .orderByDesc(ServiceConfigHistory::getVersionNo)
                        .orderByDesc(ServiceConfigHistory::getId))
                .stream().map(this::toHistoryVO).collect(Collectors.toList());
    }

    @Override
    public String resolveValue(Long companyId, String configGroup, String configKey) {
        Long company = requireCompany(companyId);
        if (!StringUtils.hasText(configGroup) || !StringUtils.hasText(configKey)) {
            throw new ServiceException("配置分组和配置键不能为空");
        }
        String group = configGroup.trim();
        String key = configKey.trim();
        ServiceConfig config = configMapper.selectOne(Wrappers.<ServiceConfig>lambdaQuery()
                .eq(ServiceConfig::getCompanyId, company)
                .eq(ServiceConfig::getConfigGroup, group)
                .eq(ServiceConfig::getConfigKey, key)
                .eq(ServiceConfig::getIsEnabled, 1)
                .last("LIMIT 1"));
        if (config == null) {
            throw new ServiceException("未找到可用的服务配置：" + group + "/" + key);
        }
        return config.getConfigValue();
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(ServiceConfigUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ConfigConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String group = ValueFormats.requireText(request.getConfigGroup(), "配置分组", 64);
        String configKey = ValueFormats.requireText(request.getConfigKey(), "配置键", 128);
        String configName = ValueFormats.requireText(request.getConfigName(), "配置名称", 128);
        String configValue = ValueFormats.requireText(request.getConfigValue(), "配置值", 65535);
        String valueType = normalizeValueType(request.getValueType(), ConfigConstants.TYPE_JSON);
        String description = ValueFormats.trimToNull(request.getDescription(), 500, "配置说明");
        Integer isEnabled = request.getIsEnabled() == null ? Integer.valueOf(1) : request.getIsEnabled();
        if (isEnabled != 0 && isEnabled != 1) {
            throw new ServiceException("启用状态只能为 0 或 1");
        }
        String changeReason = ValueFormats.trimToNull(request.getChangeReason(), 1000, "变更原因");
        if (changeReason == null) {
            changeReason = ConfigConstants.DEFAULT_CREATE_CHANGE_REASON;
        }
        Long existing = configMapper.selectCount(Wrappers.<ServiceConfig>lambdaQuery()
                .eq(ServiceConfig::getCompanyId, companyId)
                .eq(ServiceConfig::getConfigGroup, group)
                .eq(ServiceConfig::getConfigKey, configKey));
        if (existing != null && existing > 0L) {
            throw new ServiceException("该公司下配置分组与配置键已存在");
        }
        ServiceConfig config = new ServiceConfig();
        config.setCompanyId(companyId);
        config.setConfigGroup(group);
        config.setConfigKey(configKey);
        config.setConfigName(configName);
        config.setConfigValue(configValue);
        config.setValueType(valueType);
        config.setDescription(description);
        config.setIsEnabled(isEnabled);
        config.setVersionNo(1);
        config.setEffectiveAt(request.getEffectiveAt());
        LocalDateTime now = LocalDateTime.now();
        ServiceConfigHistory history = new ServiceConfigHistory();
        history.setVersionNo(1);
        history.setBeforeValue(null);
        history.setAfterValue(configValue);
        history.setChangeReason(changeReason);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        return String.valueOf(txService.create(config, history, operator, key, fingerprint));
    }

    @Override
    public void update(ServiceConfigUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ServiceConfig current = require(companyId, request.getId());
        String changeReason = ValueFormats.requireText(request.getChangeReason(), "变更原因", 1000);
        String fingerprint = fingerprint(ConfigConstants.ACTION_UPDATE, companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (StringUtils.hasText(request.getConfigGroup())
                && !current.getConfigGroup().equals(request.getConfigGroup().trim())) {
            throw new ServiceException("配置分组不允许修改");
        }
        if (StringUtils.hasText(request.getConfigKey())
                && !current.getConfigKey().equals(request.getConfigKey().trim())) {
            throw new ServiceException("配置键不允许修改");
        }
        String configName = ValueFormats.requireText(request.getConfigName(), "配置名称", 128);
        String configValue = ValueFormats.requireText(request.getConfigValue(), "配置值", 65535);
        String valueType = normalizeValueType(request.getValueType(), current.getValueType());
        String description = ValueFormats.trimToNull(request.getDescription(), 500, "配置说明");
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        ServiceConfig patch = new ServiceConfig();
        patch.setId(current.getId());
        patch.setConfigName(configName);
        patch.setConfigValue(configValue);
        patch.setValueType(valueType);
        patch.setDescription(description);
        patch.setEffectiveAt(request.getEffectiveAt());
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        ServiceConfigHistory history = new ServiceConfigHistory();
        history.setVersionNo(newVersion);
        history.setBeforeValue(current.getConfigValue());
        history.setAfterValue(configValue);
        history.setChangeReason(changeReason);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        txService.update(companyId, current, patch, history, operator, key, fingerprint);
    }

    @Override
    public void enable(Long companyId, Long id, String rawKey) {
        setEnabled(companyId, id, 1, ConfigConstants.ACTION_ENABLE, rawKey);
    }

    @Override
    public void disable(Long companyId, Long id, String rawKey) {
        setEnabled(companyId, id, 0, ConfigConstants.ACTION_DISABLE, rawKey);
    }

    // ------------------------------------------------------------ 内部

    private void setEnabled(Long companyIdRaw, Long id, int target, String actionCode, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        ServiceConfig current = require(companyId, id);
        if (current.getIsEnabled() != null && current.getIsEnabled() == target) {
            throw new ServiceException(target == 1 ? "配置已处于启用状态" : "配置已处于停用状态");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, actionCode,
                str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceConfig patch = new ServiceConfig();
        patch.setIsEnabled(target);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.toggle(companyId, current, patch, actionCode, null, operator, key, fingerprint);
    }

    private String normalizeValueType(String raw, String defaultType) {
        if (!StringUtils.hasText(raw)) {
            return defaultType;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!ConfigConstants.VALUE_TYPES.contains(normalized)) {
            throw new ServiceException("配置值类型不正确，仅支持 STRING/NUMBER/BOOLEAN/JSON");
        }
        return normalized;
    }

    private ServiceConfig require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少配置ID");
        }
        ServiceConfig current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("服务配置不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, ServiceConfigUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(trim(request.getConfigGroup()), trim(request.getConfigKey()),
                    trim(request.getConfigName()), trim(request.getConfigValue()),
                    trim(request.getValueType()), trim(request.getDescription()),
                    str(request.getIsEnabled()), str(request.getEffectiveAt()),
                    trim(request.getChangeReason())));
        }
        return RequestFingerprint.of(parts);
    }

    private ServiceConfigVO toVO(ServiceConfig config) {
        ServiceConfigVO vo = new ServiceConfigVO();
        vo.setId(ValueFormats.id(config.getId()));
        vo.setCompanyId(ValueFormats.id(config.getCompanyId()));
        vo.setConfigGroup(config.getConfigGroup());
        vo.setConfigKey(config.getConfigKey());
        vo.setConfigName(config.getConfigName());
        vo.setConfigValue(config.getConfigValue());
        vo.setValueType(config.getValueType());
        vo.setDescription(config.getDescription());
        vo.setIsEnabled(config.getIsEnabled());
        vo.setVersionNo(config.getVersionNo());
        vo.setEffectiveAt(ValueFormats.dateTime(config.getEffectiveAt()));
        vo.setCreatedBy(ValueFormats.id(config.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(config.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(config.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(config.getUpdatedAt()));
        return vo;
    }

    private ServiceConfigHistoryVO toHistoryVO(ServiceConfigHistory history) {
        ServiceConfigHistoryVO vo = new ServiceConfigHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setConfigId(ValueFormats.id(history.getConfigId()));
        vo.setVersionNo(history.getVersionNo());
        vo.setBeforeValue(history.getBeforeValue());
        vo.setAfterValue(history.getAfterValue());
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setReviewerId(ValueFormats.id(history.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(history.getReviewedAt()));
        vo.setReviewResult(history.getReviewResult());
        vo.setReviewComment(history.getReviewComment());
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
