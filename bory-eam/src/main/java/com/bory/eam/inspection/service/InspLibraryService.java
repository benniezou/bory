package com.bory.eam.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.dto.InspStandardItemInput;
import com.bory.eam.inspection.dto.InspStandardOptionInput;
import com.bory.eam.inspection.dto.InspStandardSaveRequest;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** 统一巡检引擎基础资料：项目、规则/选项、API配置、模板、业务对象配置。 */
@Service
public class InspLibraryService {

    private static final String MASK = "******";
    private static final Set<String> STANDARD_ITEM_TYPES = Set.of("TEXT", "NUMBER", "BOOLEAN", "SELECT",
            "DATETIME", "IMAGE", "REMARK");
    private static final Set<String> TEMPLATE_STATUSES = Set.of(InspConstants.TEMPLATE_DRAFT,
            InspConstants.TEMPLATE_ACTIVE, InspConstants.STATUS_INACTIVE);

    private final InspItemMapper itemMapper;
    private final InspItemOptionMapper optionMapper;
    private final InspItemRuleMapper ruleMapper;
    private final InspApiConfigMapper apiConfigMapper;
    private final InspApiMappingMapper apiMappingMapper;
    private final InspTemplateMapper templateMapper;
    private final InspTemplateItemMapper templateItemMapper;
    private final InspObjectConfigMapper objectConfigMapper;
    private final InspObjectItemMapper objectItemMapper;
    private final InspPlanMapper planMapper;
    private final InspPlanObjectMapper planObjectMapper;
    private final InspSupport support;
    private final InspObjectPort objectPort;
    private final BusinessNumberGenerator numberGenerator;

    public InspLibraryService(InspItemMapper itemMapper, InspItemOptionMapper optionMapper,
                              InspItemRuleMapper ruleMapper, InspApiConfigMapper apiConfigMapper,
                              InspApiMappingMapper apiMappingMapper, InspTemplateMapper templateMapper,
                              InspTemplateItemMapper templateItemMapper,
                              InspObjectConfigMapper objectConfigMapper, InspObjectItemMapper objectItemMapper,
                              InspPlanMapper planMapper, InspPlanObjectMapper planObjectMapper,
                              InspSupport support, InspObjectPort objectPort,
                              BusinessNumberGenerator numberGenerator) {
        this.itemMapper = itemMapper;
        this.optionMapper = optionMapper;
        this.ruleMapper = ruleMapper;
        this.apiConfigMapper = apiConfigMapper;
        this.apiMappingMapper = apiMappingMapper;
        this.templateMapper = templateMapper;
        this.templateItemMapper = templateItemMapper;
        this.objectConfigMapper = objectConfigMapper;
        this.objectItemMapper = objectItemMapper;
        this.planMapper = planMapper;
        this.planObjectMapper = planObjectMapper;
        this.support = support;
        this.objectPort = objectPort;
        this.numberGenerator = numberGenerator;
    }

    private OperatorContext operator() {
        return OperatorContext.current();
    }

    private LocalDateTime now() {
        return LocalDateTime.now();
    }

    // ------------------------------------------------------------ 项目

    public IPage<InspItem> pageItems(Integer pageNum, Integer pageSize, String businessDomain, String itemUsage,
                                     String status, String keyword) {
        return itemMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspItem>lambdaQuery()
                        .eq(StringUtils.hasText(businessDomain), InspItem::getBusinessDomain,
                                support.upper(businessDomain))
                        .eq(StringUtils.hasText(itemUsage), InspItem::getItemUsage, support.upper(itemUsage))
                        .eq(StringUtils.hasText(status), InspItem::getStatus, support.upper(status))
                        .and(StringUtils.hasText(keyword), w -> w.like(InspItem::getItemName, keyword.trim())
                                .or().like(InspItem::getItemCode, keyword.trim()))
                        .orderByAsc(InspItem::getSortNo).orderByDesc(InspItem::getId));
    }

    public InspItem requireItem(Long id) {
        InspItem item = id == null ? null : itemMapper.selectById(id);
        if (item == null) {
            throw new ServiceException("检查项目不存在：" + id);
        }
        return item;
    }

    public Map<String, Object> itemDetail(Long id) {
        InspItem item = requireItem(id);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("item", item);
        detail.put("options", optionMapper.selectList(Wrappers.<InspItemOption>lambdaQuery()
                .eq(InspItemOption::getItemId, id).orderByAsc(InspItemOption::getSortNo)));
        detail.put("rules", ruleMapper.selectList(Wrappers.<InspItemRule>lambdaQuery()
                .eq(InspItemRule::getItemId, id).orderByAsc(InspItemRule::getPriorityNo)));
        return detail;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspItem createItem(InspItem input) {
        OperatorContext op = operator();
        InspItem item = new InspItem();
        applyItemFields(item, input, true);
        if (!StringUtils.hasText(item.getItemCode())) {
            item.setItemCode(numberGenerator.next(InspConstants.NUMBER_ITEM, null));
        }
        requireUniqueItemCode(item.getItemCode(), null);
        item.setVersionNo(1);
        item.setStatus(support.normalizeEnum(input.getStatus(), Set.of(InspConstants.STATUS_ACTIVE, InspConstants.STATUS_INACTIVE),
                "项目状态", InspConstants.STATUS_ACTIVE));
        item.setCreateBy(op.getOperatorId());
        item.setCreateTime(now());
        item.setUpdateBy(op.getOperatorId());
        item.setUpdateTime(item.getCreateTime());
        itemMapper.insert(item);
        return item;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspItem updateItem(Long id, InspItem input) {
        InspItem existing = requireItem(id);
        if (input.getVersionNo() != null && !Objects.equals(input.getVersionNo(), existing.getVersionNo())) {
            throw new ServiceException("项目配置已被他人修改，请刷新后重试");
        }
        OperatorContext op = operator();
        InspItem item = new InspItem();
        item.setId(existing.getId());
        applyItemFields(item, input, false);
        if (input.getItemCode() != null && StringUtils.hasText(input.getItemCode())) {
            requireUniqueItemCode(input.getItemCode().trim(), id);
        }
        item.setStatus(support.normalizeEnum(input.getStatus(), Set.of(InspConstants.STATUS_ACTIVE, InspConstants.STATUS_INACTIVE),
                "项目状态", existing.getStatus()));
        item.setVersionNo((existing.getVersionNo() == null ? 1 : existing.getVersionNo()) + 1);
        item.setUpdateBy(op.getOperatorId());
        item.setUpdateTime(now());
        int rows = itemMapper.update(item, Wrappers.<InspItem>lambdaUpdate()
                .eq(InspItem::getId, id)
                .eq(InspItem::getVersionNo, existing.getVersionNo()));
        if (rows == 0) {
            throw new ServiceException("项目配置已被他人修改，请刷新后重试");
        }
        return requireItem(id);
    }

    private void applyItemFields(InspItem target, InspItem input, boolean creating) {
        if (input == null) {
            throw new ServiceException("项目信息不能为空");
        }
        if (creating || input.getItemCode() != null) {
            target.setItemCode(support.text(input.getItemCode(), "项目编码", 64));
        }
        if (creating) {
            target.setItemName(support.requireText(input.getItemName(), "项目名称", 128));
        } else if (input.getItemName() != null) {
            target.setItemName(support.requireText(input.getItemName(), "项目名称", 128));
        }
        if (creating) {
            target.setBusinessDomain(support.requireEnum(input.getBusinessDomain(), InspConstants.DOMAINS, "业务域"));
        } else if (input.getBusinessDomain() != null) {
            target.setBusinessDomain(support.requireEnum(input.getBusinessDomain(), InspConstants.DOMAINS, "业务域"));
        }
        if (creating) {
            target.setItemUsage(support.requireEnum(input.getItemUsage(), InspConstants.ITEM_USAGES, "项目用途"));
        } else if (input.getItemUsage() != null) {
            target.setItemUsage(support.requireEnum(input.getItemUsage(), InspConstants.ITEM_USAGES, "项目用途"));
        }
        if (creating || input.getDataType() != null) {
            target.setDataType(support.requireEnum(input.getDataType(), InspConstants.DATA_TYPES, "数据类型"));
        }
        target.setCategoryCode(support.text(input.getCategoryCode(), "分类编码", 64));
        target.setDataSource(support.normalizeEnum(input.getDataSource(), InspConstants.DATA_SOURCES, "数据来源",
                InspConstants.SOURCE_MANUAL));
        target.setCollectionStrategy(support.normalizeEnum(input.getCollectionStrategy(), InspConstants.COLLECTION_STRATEGIES,
                "采集策略", InspConstants.COLLECTION_EDITABLE));
        target.setUnit(support.text(input.getUnit(), "计量单位", 32));
        target.setDefaultValue(support.normalizeJson(input.getDefaultValue(), "默认值", 4000));
        target.setFieldConfig(support.normalizeJson(input.getFieldConfig(), "控件配置", 8000));
        target.setDescription(support.text(input.getDescription(), "项目说明", 1000));
        target.setIsRequired(support.flag(input.getIsRequired(), creating ? 1 : 0, "是否必填"));
        target.setAllowNa(support.flag(input.getAllowNa(), creating ? 0 : 0, "是否允许不适用"));
        target.setRequireRemarkOnAbnormal(support.flag(input.getRequireRemarkOnAbnormal(), 1, "异常必填说明"));
        target.setRequirePhotoOnAbnormal(support.flag(input.getRequirePhotoOnAbnormal(), 0, "异常必传照片"));
        target.setSortNo(input.getSortNo() == null ? 0 : input.getSortNo());
        target.setRemark(support.text(input.getRemark(), "备注", 500));
    }

    private void requireUniqueItemCode(String itemCode, Long excludeId) {
        Long count = itemMapper.selectCount(Wrappers.<InspItem>lambdaQuery()
                .eq(InspItem::getItemCode, itemCode)
                .ne(excludeId != null, InspItem::getId, excludeId));
        if (count != null && count > 0) {
            throw new ServiceException("项目编码已存在：" + itemCode);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(Long id) {
        requireItem(id);
        Long used = templateItemMapper.selectCount(Wrappers.<InspTemplateItem>lambdaQuery()
                .eq(InspTemplateItem::getItemId, id));
        if (used != null && used > 0) {
            throw new ServiceException("项目已被模板引用，不能删除");
        }
        Long objUsed = objectItemMapper.selectCount(Wrappers.<InspObjectItem>lambdaQuery()
                .eq(InspObjectItem::getItemId, id));
        if (objUsed != null && objUsed > 0) {
            throw new ServiceException("项目已被对象配置引用，不能删除");
        }
        itemMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceOptions(Long itemId, List<InspItemOption> inputs) {
        requireItem(itemId);
        OperatorContext op = operator();
        LocalDateTime now = now();
        optionMapper.delete(Wrappers.<InspItemOption>lambdaQuery().eq(InspItemOption::getItemId, itemId));
        Set<String> codes = new HashSet<>();
        List<InspItemOption> list = inputs == null ? List.of() : inputs;
        for (InspItemOption input : list) {
            if (input == null) continue;
            InspItemOption option = new InspItemOption();
            option.setItemId(itemId);
            option.setOptionCode(support.requireText(input.getOptionCode(), "选项编码", 64));
            if (!codes.add(option.getOptionCode())) {
                throw new ServiceException("选项编码重复：" + option.getOptionCode());
            }
            option.setOptionLabel(support.requireText(input.getOptionLabel(), "选项名称", 128));
            option.setOptionValue(support.firstNonBlank(input.getOptionValue(), option.getOptionCode()));
            option.setIsAbnormal(support.flag(input.getIsAbnormal(), 0, "是否异常选项"));
            option.setIsDefault(support.flag(input.getIsDefault(), 0, "是否默认选项"));
            option.setSortNo(input.getSortNo() == null ? 0 : input.getSortNo());
            option.setStatus(support.normalizeEnum(input.getStatus(), Set.of(InspConstants.STATUS_ACTIVE, InspConstants.STATUS_INACTIVE),
                    "选项状态", InspConstants.STATUS_ACTIVE));
            option.setCreateBy(op.getOperatorId());
            option.setCreateTime(now);
            option.setUpdateBy(op.getOperatorId());
            option.setUpdateTime(now);
            optionMapper.insert(option);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceRules(Long itemId, List<InspItemRule> inputs) {
        requireItem(itemId);
        OperatorContext op = operator();
        LocalDateTime now = now();
        ruleMapper.delete(Wrappers.<InspItemRule>lambdaQuery().eq(InspItemRule::getItemId, itemId));
        Set<String> codes = new HashSet<>();
        List<InspItemRule> list = inputs == null ? List.of() : inputs;
        for (InspItemRule input : list) {
            if (input == null) continue;
            InspItemRule rule = new InspItemRule();
            rule.setItemId(itemId);
            rule.setRuleCode(support.requireText(input.getRuleCode(), "规则编码", 64));
            if (!codes.add(rule.getRuleCode())) {
                throw new ServiceException("规则编码重复：" + rule.getRuleCode());
            }
            rule.setRuleName(support.requireText(input.getRuleName(), "规则名称", 128));
            rule.setRuleType(support.requireEnum(input.getRuleType(), InspConstants.RULE_TYPES, "规则类型"));
            rule.setRuleExpression(support.requireJson(input.getRuleExpression(), "规则表达式"));
            validateRuleExpression(rule.getRuleType(), rule.getRuleExpression());
            rule.setResultLevel(support.normalizeEnum(input.getResultLevel(), InspConstants.LEVELS, "异常级别",
                    InspConstants.LEVEL_MEDIUM));
            rule.setPriorityNo(input.getPriorityNo() == null ? 100 : input.getPriorityNo());
            rule.setEnabled(support.flag(input.getEnabled(), 1, "规则启用"));
            rule.setEffectiveFrom(input.getEffectiveFrom());
            rule.setEffectiveTo(input.getEffectiveTo());
            if (rule.getEffectiveFrom() != null && rule.getEffectiveTo() != null
                    && rule.getEffectiveTo().isBefore(rule.getEffectiveFrom())) {
                throw new ServiceException("规则失效时间不能早于生效时间");
            }
            rule.setCreateBy(op.getOperatorId());
            rule.setCreateTime(now);
            rule.setUpdateBy(op.getOperatorId());
            rule.setUpdateTime(now);
            ruleMapper.insert(rule);
        }
    }

    private void validateRuleExpression(String ruleType, String json) {
        tools.jackson.databind.JsonNode node = support.readJson(json, "规则表达式");
        if (node == null || !node.isObject()) {
            throw new ServiceException("规则表达式必须是 JSON 对象");
        }
        if (InspConstants.RULE_EXPRESSION.equals(ruleType)) {
            String op = node.path("operator").asText("").trim();
            if (!List.of("GT", "GTE", "LT", "LTE", "EQ", "NE", "BETWEEN", "NOT_BETWEEN").contains(op)) {
                throw new ServiceException("EXPRESSION 规则 operator 不合法");
            }
        }
    }

    /** 生成项目的规则快照：规则 + 异常选项自动并入 OPTION 规则。 */
    public String buildRuleSnapshot(Long itemId) {
        List<InspItemRule> rules = ruleMapper.selectList(Wrappers.<InspItemRule>lambdaQuery()
                .eq(InspItemRule::getItemId, itemId).eq(InspItemRule::getEnabled, 1)
                .orderByAsc(InspItemRule::getPriorityNo));
        List<InspItemOption> options = optionMapper.selectList(Wrappers.<InspItemOption>lambdaQuery()
                .eq(InspItemOption::getItemId, itemId).eq(InspItemOption::getIsAbnormal, 1)
                .eq(InspItemOption::getStatus, InspConstants.STATUS_ACTIVE));
        List<Map<String, Object>> snapshot = new ArrayList<>();
        for (InspItemRule rule : rules) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("ruleCode", rule.getRuleCode());
            row.put("ruleName", rule.getRuleName());
            row.put("ruleType", rule.getRuleType());
            row.put("ruleExpression", rule.getRuleExpression());
            row.put("resultLevel", rule.getResultLevel());
            row.put("priorityNo", rule.getPriorityNo());
            snapshot.add(row);
        }
        if (!options.isEmpty()) {
            List<String> abnormalValues = options.stream()
                    .map(o -> support.firstNonBlank(o.getOptionValue(), o.getOptionCode())).toList();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("ruleCode", "OPTION_ABNORMAL");
            row.put("ruleName", "异常选项判定");
            row.put("ruleType", InspConstants.RULE_OPTION);
            row.put("ruleExpression", Map.of("abnormalValues", abnormalValues));
            row.put("resultLevel", InspConstants.LEVEL_MEDIUM);
            snapshot.add(row);
        }
        return support.toJson(snapshot);
    }

    /** 生成任务快照用：按排序输出启用选项（选项值/名称/是否异常/是否默认）。 */
    public List<Map<String, Object>> optionsSnapshot(Long itemId) {
        List<InspItemOption> options = optionMapper.selectList(Wrappers.<InspItemOption>lambdaQuery()
                .eq(InspItemOption::getItemId, itemId)
                .eq(InspItemOption::getStatus, InspConstants.STATUS_ACTIVE)
                .orderByAsc(InspItemOption::getSortNo).orderByAsc(InspItemOption::getId));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (InspItemOption option : options) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("optionValue", support.firstNonBlank(option.getOptionValue(), option.getOptionCode()));
            row.put("optionLabel", support.firstNonBlank(option.getOptionLabel(), option.getOptionCode()));
            row.put("isAbnormal", option.getIsAbnormal() == null ? 0 : option.getIsAbnormal());
            row.put("isDefault", option.getIsDefault() == null ? 0 : option.getIsDefault());
            rows.add(row);
        }
        return rows;
    }

    // ------------------------------------------------------------ API 配置（仅维护配置，不主动外呼）

    public IPage<InspApiConfig> pageApiConfigs(Integer pageNum, Integer pageSize, String businessDomain, String keyword) {
        IPage<InspApiConfig> page = apiConfigMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspApiConfig>lambdaQuery()
                        .eq(StringUtils.hasText(businessDomain), InspApiConfig::getBusinessDomain, support.upper(businessDomain))
                        .and(StringUtils.hasText(keyword), w -> w.like(InspApiConfig::getApiName, keyword.trim())
                                .or().like(InspApiConfig::getApiCode, keyword.trim()))
                        .orderByDesc(InspApiConfig::getId));
        page.getRecords().forEach(c -> c.setCredentialRef(mask(c.getCredentialRef())));
        return page;
    }

    public Map<String, Object> apiConfigDetail(Long id) {
        InspApiConfig config = requireApiConfig(id);
        config.setCredentialRef(mask(config.getCredentialRef()));
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("config", config);
        detail.put("mappings", apiMappingMapper.selectList(Wrappers.<InspApiMapping>lambdaQuery()
                .eq(InspApiMapping::getApiConfigId, id).orderByAsc(InspApiMapping::getId)));
        return detail;
    }

    public InspApiConfig requireApiConfig(Long id) {
        InspApiConfig config = id == null ? null : apiConfigMapper.selectById(id);
        if (config == null) {
            throw new ServiceException("API配置不存在：" + id);
        }
        return config;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspApiConfig createApiConfig(InspApiConfig input) {
        OperatorContext op = operator();
        InspApiConfig config = new InspApiConfig();
        applyApiConfig(config, input, null);
        config.setCreateBy(op.getOperatorId());
        config.setCreateTime(now());
        config.setUpdateBy(op.getOperatorId());
        config.setUpdateTime(config.getCreateTime());
        apiConfigMapper.insert(config);
        return config;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspApiConfig updateApiConfig(Long id, InspApiConfig input) {
        InspApiConfig existing = requireApiConfig(id);
        OperatorContext op = operator();
        InspApiConfig config = new InspApiConfig();
        config.setId(id);
        applyApiConfig(config, input, existing);
        config.setUpdateBy(op.getOperatorId());
        config.setUpdateTime(now());
        apiConfigMapper.updateById(config);
        return requireApiConfig(id);
    }

    private void applyApiConfig(InspApiConfig target, InspApiConfig input, InspApiConfig existing) {
        if (input == null) throw new ServiceException("API配置不能为空");
        if (existing == null) {
            target.setApiCode(support.requireText(input.getApiCode(), "API编码", 64));
            long dup = apiConfigMapper.selectCount(Wrappers.<InspApiConfig>lambdaQuery()
                    .eq(InspApiConfig::getApiCode, target.getApiCode()));
            if (dup > 0) throw new ServiceException("API编码已存在：" + target.getApiCode());
            target.setBusinessDomain(support.requireEnum(input.getBusinessDomain(), InspConstants.DOMAINS, "业务域"));
        } else if (StringUtils.hasText(input.getApiCode()) && !input.getApiCode().trim().equals(existing.getApiCode())) {
            target.setApiCode(support.requireText(input.getApiCode(), "API编码", 64));
            long dup = apiConfigMapper.selectCount(Wrappers.<InspApiConfig>lambdaQuery()
                    .eq(InspApiConfig::getApiCode, target.getApiCode()).ne(InspApiConfig::getId, existing.getId()));
            if (dup > 0) throw new ServiceException("API编码已存在：" + target.getApiCode());
        }
        if (existing == null) {
            target.setApiName(support.requireText(input.getApiName(), "API名称", 128));
            target.setEndpointUrl(support.requireText(input.getEndpointUrl(), "接口地址", 1000));
        } else {
            if (input.getApiName() != null) target.setApiName(support.requireText(input.getApiName(), "API名称", 128));
            if (input.getEndpointUrl() != null) target.setEndpointUrl(support.requireText(input.getEndpointUrl(), "接口地址", 1000));
            target.setBusinessDomain(support.requireEnum(input.getBusinessDomain(), InspConstants.DOMAINS, "业务域"));
        }
        target.setEndpointType(support.firstNonBlank(input.getEndpointType(), "HTTP").toUpperCase());
        target.setHttpMethod(support.normalizeEnum(input.getHttpMethod(), Set.of("GET", "POST"), "HTTP方法", "GET"));
        target.setAuthType(support.normalizeEnum(input.getAuthType(), Set.of("NONE", "BEARER", "API_KEY"), "认证方式", "NONE"));
        if (input.getCredentialRef() != null) {
            if (MASK.equals(input.getCredentialRef())) {
                if (existing != null) {
                    // 脱敏占位符不覆盖原引用
                }
            } else {
                target.setCredentialRef(support.text(input.getCredentialRef(), "凭据引用", 256));
            }
        }
        target.setRequestConfig(support.normalizeJson(input.getRequestConfig(), "请求配置", 65535));
        target.setResponseConfig(support.normalizeJson(input.getResponseConfig(), "响应配置", 65535));
        target.setTimeoutMs(input.getTimeoutMs() == null ? 10000 : Math.max(100, Math.min(input.getTimeoutMs(), 120000)));
        target.setRetryTimes(input.getRetryTimes() == null ? 1 : Math.max(0, Math.min(input.getRetryTimes(), 5)));
        target.setEnabled(support.flag(input.getEnabled(), existing == null ? 1 : 0, "是否启用"));
        target.setRemark(support.text(input.getRemark(), "备注", 500));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteApiConfig(Long id) {
        requireApiConfig(id);
        apiMappingMapper.delete(Wrappers.<InspApiMapping>lambdaQuery().eq(InspApiMapping::getApiConfigId, id));
        apiConfigMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceMappings(Long apiConfigId, List<InspApiMapping> inputs) {
        requireApiConfig(apiConfigId);
        OperatorContext op = operator();
        LocalDateTime now = now();
        apiMappingMapper.delete(Wrappers.<InspApiMapping>lambdaQuery().eq(InspApiMapping::getApiConfigId, apiConfigId));
        for (InspApiMapping input : inputs == null ? List.<InspApiMapping>of() : inputs) {
            if (input == null) continue;
            requireItem(input.getItemId());
            InspApiMapping row = new InspApiMapping();
            row.setApiConfigId(apiConfigId);
            row.setItemId(input.getItemId());
            row.setTargetField(support.firstNonBlank(input.getTargetField(), "value"));
            row.setRequestMapping(support.normalizeJson(input.getRequestMapping(), "请求映射", 8000));
            row.setResponsePath(support.requireText(input.getResponsePath(), "响应路径", 500));
            row.setValueTransform(support.normalizeJson(input.getValueTransform(), "值转换配置", 8000));
            row.setNullPolicy(support.normalizeEnum(input.getNullPolicy(), Set.of("ERROR", "EMPTY", "DEFAULT"), "空值策略", "ERROR"));
            row.setEnabled(support.flag(input.getEnabled(), 1, "是否启用"));
            row.setCreateBy(op.getOperatorId());
            row.setCreateTime(now);
            row.setUpdateBy(op.getOperatorId());
            row.setUpdateTime(now);
            apiMappingMapper.insert(row);
        }
    }

    private String mask(String value) {
        return StringUtils.hasText(value) ? MASK : null;
    }

    // ------------------------------------------------------------ 巡检标准（insp_template 统一承载，项次独占内联维护）

    public IPage<InspTemplate> pageTemplates(Integer pageNum, Integer pageSize, String businessDomain,
                                             String itemUsage, String status, String keyword,
                                             String objectType, String categoryCode, String formStyle) {
        String normalizedObjectType = StringUtils.hasText(objectType) ? support.upper(objectType) : null;
        String normalizedCategory = StringUtils.hasText(categoryCode) ? categoryCode.trim() : null;
        IPage<InspTemplate> page = templateMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspTemplate>lambdaQuery()
                        .eq(StringUtils.hasText(businessDomain), InspTemplate::getBusinessDomain, support.upper(businessDomain))
                        .eq(StringUtils.hasText(itemUsage), InspTemplate::getItemUsage, support.upper(itemUsage))
                        .eq(StringUtils.hasText(status), InspTemplate::getStatus, support.upper(status))
                        .apply(normalizedObjectType != null,
                                "JSON_CONTAINS(applicable_object_types, JSON_QUOTE({0}))", normalizedObjectType)
                        .eq(normalizedCategory != null, InspTemplate::getCategoryCode, normalizedCategory)
                        .eq(StringUtils.hasText(formStyle), InspTemplate::getFormStyle, support.upper(formStyle))
                        .and(StringUtils.hasText(keyword), w -> w.like(InspTemplate::getTemplateName, keyword.trim())
                                .or().like(InspTemplate::getTemplateCode, keyword.trim()))
                        .orderByDesc(InspTemplate::getId));
        fillItemCounts(page.getRecords());
        return page;
    }

    private void fillItemCounts(List<InspTemplate> records) {
        if (records == null || records.isEmpty()) return;
        List<Long> ids = records.stream().map(InspTemplate::getId).toList();
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<InspTemplateItem> qw =
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
        qw.select("template_id AS templateId", "COUNT(*) AS itemCount")
                .in("template_id", ids).groupBy("template_id");
        List<Map<String, Object>> rows = templateItemMapper.selectMaps(qw);
        Map<Long, Integer> counts = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Object tid = null;
            Object cnt = null;
            for (Map.Entry<String, Object> e : row.entrySet()) {
                if (e.getKey() == null) continue;
                String k = e.getKey().replace("_", "").toLowerCase(Locale.ROOT);
                if ("templateid".equals(k)) tid = e.getValue();
                if ("itemcount".equals(k)) cnt = e.getValue();
            }
            if (tid instanceof Number && cnt instanceof Number) {
                counts.put(((Number) tid).longValue(), ((Number) cnt).intValue());
            }
        }
        records.forEach(t -> t.setItemCount(counts.getOrDefault(t.getId(), 0)));
    }

    public Map<String, Object> templateDetail(Long id) {
        InspTemplate template = requireTemplate(id);
        List<InspTemplateItem> links = templateItemMapper.selectList(Wrappers.<InspTemplateItem>lambdaQuery()
                .eq(InspTemplateItem::getTemplateId, id)
                .orderByAsc(InspTemplateItem::getSortNo).orderByAsc(InspTemplateItem::getId));
        List<Map<String, Object>> items = new ArrayList<>();
        for (InspTemplateItem link : links) {
            InspItem item = itemMapper.selectById(link.getItemId());
            if (item == null) continue;
            items.add(standardItemView(item, link));
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("template", template);
        detail.put("objectType", objectTypeOf(template));
        detail.put("items", items);
        return detail;
    }

    private Map<String, Object> standardItemView(InspItem item, InspTemplateItem link) {
        JsonNode cfg = support.readJson(item.getFieldConfig(), "控件配置");
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("itemId", item.getId());
        view.put("itemCode", item.getItemCode());
        view.put("itemName", item.getItemName());
        view.put("itemType", resolveItemType(item));
        view.put("dataType", item.getDataType());
        view.put("required", link.getIsRequired() == null ? 0 : link.getIsRequired());
        view.put("requirePhoto", link.getRequirePhoto() == null ? 0 : link.getRequirePhoto());
        view.put("sortNo", link.getSortNo());
        view.put("unit", item.getUnit());
        view.put("versionNo", item.getVersionNo());
        if (cfg != null) {
            if (cfg.hasNonNull("maxLength")) view.put("maxLength", cfg.get("maxLength").asInt());
            if (cfg.hasNonNull("maxCount")) view.put("maxCount", cfg.get("maxCount").asInt());
            if (cfg.hasNonNull("precision")) view.put("precision", cfg.get("precision").asInt());
            if (cfg.hasNonNull("trueLabel")) view.put("trueLabel", cfg.get("trueLabel").asText());
            if (cfg.hasNonNull("falseLabel")) view.put("falseLabel", cfg.get("falseLabel").asText());
        }
        if (InspConstants.DATA_TYPE_NUMBER.equals(item.getDataType())) {
            List<InspItemRule> rules = ruleMapper.selectList(Wrappers.<InspItemRule>lambdaQuery()
                    .eq(InspItemRule::getItemId, item.getId())
                    .eq(InspItemRule::getRuleType, InspConstants.RULE_NUMBER)
                    .orderByAsc(InspItemRule::getPriorityNo));
            for (InspItemRule rule : rules) {
                JsonNode expr = support.readJson(rule.getRuleExpression(), "规则表达式");
                if (expr != null && expr.isObject()) {
                    if (expr.hasNonNull("min")) view.put("minValue", new BigDecimal(expr.get("min").asText()));
                    if (expr.hasNonNull("max")) view.put("maxValue", new BigDecimal(expr.get("max").asText()));
                    break;
                }
            }
        }
        if (InspConstants.DATA_TYPE_SINGLE_SELECT.equals(item.getDataType())) {
            List<InspItemOption> options = optionMapper.selectList(Wrappers.<InspItemOption>lambdaQuery()
                    .eq(InspItemOption::getItemId, item.getId())
                    .orderByAsc(InspItemOption::getSortNo).orderByAsc(InspItemOption::getId));
            List<Map<String, Object>> optionViews = new ArrayList<>();
            for (InspItemOption o : options) {
                Map<String, Object> ov = new LinkedHashMap<>();
                ov.put("optionLabel", o.getOptionLabel());
                ov.put("optionValue", o.getOptionValue());
                ov.put("isAbnormal", o.getIsAbnormal() == null ? 0 : o.getIsAbnormal());
                ov.put("isDefault", o.getIsDefault() == null ? 0 : o.getIsDefault());
                ov.put("sortNo", o.getSortNo());
                optionViews.add(ov);
            }
            view.put("options", optionViews);
        }
        return view;
    }

    private String resolveItemType(InspItem item) {
        String dataType = item.getDataType();
        if (InspConstants.DATA_TYPE_TEXT.equals(dataType)) {
            JsonNode cfg = support.readJson(item.getFieldConfig(), "控件配置");
            if (cfg != null && cfg.hasNonNull("multiline") && cfg.get("multiline").asBoolean(false)) return "REMARK";
            return "TEXT";
        }
        if (InspConstants.DATA_TYPE_NUMBER.equals(dataType)) return "NUMBER";
        if (InspConstants.DATA_TYPE_BOOLEAN.equals(dataType)) return "BOOLEAN";
        if (InspConstants.DATA_TYPE_SINGLE_SELECT.equals(dataType)) return "SELECT";
        if (InspConstants.DATA_TYPE_DATETIME.equals(dataType)) return "DATETIME";
        if (InspConstants.DATA_TYPE_FILE.equals(dataType)) return "IMAGE";
        return dataType;
    }

    private String objectTypeOf(InspTemplate template) {
        JsonNode node = support.readJson(template.getApplicableObjectTypes(), "适用对象类型");
        if (node != null && node.isArray() && !node.isEmpty()) {
            return node.get(0).asText();
        }
        return null;
    }

    private String domainOf(String objectType) {
        return InspConstants.OBJECT_EQUIPMENT.equals(objectType) ? InspConstants.DOMAIN_EAM : InspConstants.DOMAIN_ADM;
    }

    public InspTemplate requireTemplate(Long id) {
        InspTemplate template = id == null ? null : templateMapper.selectById(id);
        if (template == null) {
            throw new ServiceException("巡检标准不存在：" + id);
        }
        return template;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspTemplate createStandard(InspStandardSaveRequest input) {
        if (input == null) throw new ServiceException("巡检标准信息不能为空");
        OperatorContext op = operator();
        LocalDateTime now = now();
        String objectType = support.requireEnum(input.getObjectType(), InspConstants.OBJECT_TYPES, "对象类型");
        String formStyle = support.normalizeEnum(input.getFormStyle(), InspConstants.FORM_STYLES, "表单样式",
                InspConstants.FORM_STYLE_STANDARD);
        String status = support.normalizeEnum(input.getStatus(), TEMPLATE_STATUSES, "标准状态", InspConstants.TEMPLATE_DRAFT);
        List<InspStandardItemInput> itemInputs = requireStandardItems(input.getItems());
        InspTemplate template = new InspTemplate();
        template.setTemplateCode(numberGenerator.next(InspConstants.NUMBER_TEMPLATE, null));
        template.setTemplateName(support.requireText(input.getTemplateName(), "巡检名称", 128));
        template.setBusinessDomain(domainOf(objectType));
        template.setItemUsage(InspConstants.USAGE_INSPECTION);
        template.setCategoryCode(support.text(input.getCategoryCode(), "巡检分类", 64));
        template.setFormStyle(formStyle);
        template.setApplicableObjectTypes(support.toJson(List.of(objectType)));
        template.setDescription(support.text(input.getDescription(), "备注", 500));
        template.setVersionNo(1);
        template.setStatus(status);
        template.setCreateBy(op.getOperatorId());
        template.setCreateTime(now);
        template.setUpdateBy(op.getOperatorId());
        template.setUpdateTime(now);
        templateMapper.insert(template);
        syncStandardItems(template, objectType, itemInputs, op, now);
        InspTemplate saved = requireTemplate(template.getId());
        saved.setItemCount(itemInputs.size());
        return saved;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspTemplate updateStandard(Long id, InspStandardSaveRequest input) {
        if (input == null) throw new ServiceException("巡检标准信息不能为空");
        InspTemplate existing = requireTemplate(id);
        OperatorContext op = operator();
        LocalDateTime now = now();
        String objectType = support.requireEnum(input.getObjectType(), InspConstants.OBJECT_TYPES, "对象类型");
        String existingObjectType = objectTypeOf(existing);
        if (existingObjectType != null && !existingObjectType.equals(objectType) && templateReferenced(id)) {
            throw new ServiceException("巡检标准已被巡检计划引用，不能修改对象类型");
        }
        String targetStatus = support.normalizeEnum(input.getStatus(), TEMPLATE_STATUSES, "标准状态", existing.getStatus());
        if (InspConstants.TEMPLATE_DRAFT.equals(targetStatus) && !InspConstants.TEMPLATE_DRAFT.equals(existing.getStatus())) {
            throw new ServiceException("已启用或已停用的巡检标准不能退回草稿");
        }
        if (InspConstants.STATUS_INACTIVE.equals(targetStatus) && !InspConstants.STATUS_INACTIVE.equals(existing.getStatus())) {
            requireNoActivePlanReference(id);
        }
        List<InspStandardItemInput> itemInputs = requireStandardItems(input.getItems());
        String formStyle = support.normalizeEnum(input.getFormStyle(), InspConstants.FORM_STYLES, "表单样式",
                InspConstants.FORM_STYLE_STANDARD);
        String templateName = support.requireText(input.getTemplateName(), "巡检名称", 128);
        String categoryCode = support.text(input.getCategoryCode(), "巡检分类", 64);
        String description = support.text(input.getDescription(), "备注", 500);
        String typesJson = support.toJson(List.of(objectType));
        String domain = domainOf(objectType);
        int nextVersion = (existing.getVersionNo() == null ? 1 : existing.getVersionNo()) + 1;
        templateMapper.update(null, Wrappers.<InspTemplate>lambdaUpdate()
                .eq(InspTemplate::getId, id)
                .set(InspTemplate::getTemplateName, templateName)
                .set(InspTemplate::getBusinessDomain, domain)
                .set(InspTemplate::getItemUsage, InspConstants.USAGE_INSPECTION)
                .set(InspTemplate::getCategoryCode, categoryCode)
                .set(InspTemplate::getFormStyle, formStyle)
                .set(InspTemplate::getApplicableObjectTypes, typesJson)
                .set(InspTemplate::getDescription, description)
                .set(InspTemplate::getStatus, targetStatus)
                .set(InspTemplate::getVersionNo, nextVersion)
                .set(InspTemplate::getUpdateBy, op.getOperatorId())
                .set(InspTemplate::getUpdateTime, now));
        InspTemplate template = requireTemplate(id);
        syncStandardItems(template, objectType, itemInputs, op, now);
        InspTemplate saved = requireTemplate(id);
        saved.setItemCount(itemInputs.size());
        return saved;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspTemplate changeTemplateStatus(Long id, String targetStatus) {
        InspTemplate existing = requireTemplate(id);
        String target = support.requireEnum(targetStatus, TEMPLATE_STATUSES, "目标状态");
        if (target.equals(existing.getStatus())) return existing;
        if (InspConstants.TEMPLATE_DRAFT.equals(target)) {
            throw new ServiceException("巡检标准不能退回草稿");
        }
        if (InspConstants.STATUS_INACTIVE.equals(target)) {
            requireNoActivePlanReference(id);
        }
        if (InspConstants.TEMPLATE_ACTIVE.equals(target)) {
            Long itemCount = templateItemMapper.selectCount(Wrappers.<InspTemplateItem>lambdaQuery()
                    .eq(InspTemplateItem::getTemplateId, id));
            if (itemCount == null || itemCount == 0) {
                throw new ServiceException("巡检标准至少需要 1 个巡检项才能启用");
            }
        }
        OperatorContext op = operator();
        templateMapper.update(null, Wrappers.<InspTemplate>lambdaUpdate()
                .eq(InspTemplate::getId, id)
                .set(InspTemplate::getStatus, target)
                .set(InspTemplate::getUpdateBy, op.getOperatorId())
                .set(InspTemplate::getUpdateTime, now()));
        return requireTemplate(id);
    }

    private List<InspStandardItemInput> requireStandardItems(List<InspStandardItemInput> items) {
        if (items == null || items.stream().allMatch(Objects::isNull)) {
            throw new ServiceException("巡检标准至少需要 1 个巡检项");
        }
        return items;
    }

    private boolean templateReferenced(Long templateId) {
        Long planRefs = planMapper.selectCount(Wrappers.<InspPlan>lambdaQuery().eq(InspPlan::getTemplateId, templateId));
        Long objRefs = planObjectMapper.selectCount(Wrappers.<InspPlanObject>lambdaQuery().eq(InspPlanObject::getTemplateId, templateId));
        return (planRefs != null && planRefs > 0) || (objRefs != null && objRefs > 0);
    }

    private void requireNoActivePlanReference(Long templateId) {
        Long activeRefs = planMapper.selectCount(Wrappers.<InspPlan>lambdaQuery()
                .eq(InspPlan::getTemplateId, templateId).eq(InspPlan::getStatus, InspConstants.PLAN_ACTIVE));
        if (activeRefs != null && activeRefs > 0) {
            throw new ServiceException("巡检标准存在启用中的巡检计划引用，不能停用");
        }
    }

    private void syncStandardItems(InspTemplate template, String objectType, List<InspStandardItemInput> inputs,
                                   OperatorContext op, LocalDateTime now) {
        String domain = domainOf(objectType);
        List<InspTemplateItem> existingLinks = templateItemMapper.selectList(Wrappers.<InspTemplateItem>lambdaQuery()
                .eq(InspTemplateItem::getTemplateId, template.getId()));
        Map<Long, InspTemplateItem> linkByItemId = new HashMap<>();
        for (InspTemplateItem link : existingLinks) linkByItemId.put(link.getItemId(), link);
        Set<Long> keptItemIds = new HashSet<>();
        int sort = 0;
        for (InspStandardItemInput input : inputs) {
            sort++;
            if (input == null) continue;
            String itemType = support.requireEnum(input.getItemType(), STANDARD_ITEM_TYPES, "巡检项类型");
            String itemName = support.requireText(input.getItemName(), "巡检项名称", 128);
            Integer required = support.flag(input.getRequired(), 0, "是否必填");
            Integer requirePhoto = support.flag(input.getRequirePhoto(), 0, "异常要求照片");
            Integer sortNo = input.getSortNo() == null ? sort : input.getSortNo();
            String dataType = dataTypeOf(itemType);
            String unit = InspConstants.DATA_TYPE_NUMBER.equals(dataType) ? support.text(input.getUnit(), "单位", 32) : null;
            String fieldConfig = fieldConfigJson(itemType, input);
            Long inputItemId = input.getItemId();
            InspTemplateItem link = inputItemId == null ? null : linkByItemId.get(inputItemId);
            if (inputItemId != null && link == null && itemMapper.selectById(inputItemId) != null) {
                throw new ServiceException("巡检项不属于当前巡检标准：" + inputItemId);
            }
            InspItem item;
            if (link != null) {
                item = itemMapper.selectById(inputItemId);
                if (item == null) throw new ServiceException("巡检项不存在：" + inputItemId);
                if (!keptItemIds.add(item.getId())) throw new ServiceException("巡检项重复：" + itemName);
                int nextItemVersion = (item.getVersionNo() == null ? 1 : item.getVersionNo()) + 1;
                itemMapper.update(null, Wrappers.<InspItem>lambdaUpdate()
                        .eq(InspItem::getId, item.getId())
                        .set(InspItem::getItemName, itemName)
                        .set(InspItem::getBusinessDomain, domain)
                        .set(InspItem::getItemUsage, InspConstants.USAGE_INSPECTION)
                        .set(InspItem::getDataType, dataType)
                        .set(InspItem::getUnit, unit)
                        .set(InspItem::getFieldConfig, fieldConfig)
                        .set(InspItem::getIsRequired, required)
                        .set(InspItem::getAllowNa, 0)
                        .set(InspItem::getRequireRemarkOnAbnormal, 0)
                        .set(InspItem::getRequirePhotoOnAbnormal, requirePhoto)
                        .set(InspItem::getSortNo, sortNo)
                        .set(InspItem::getStatus, InspConstants.STATUS_ACTIVE)
                        .set(InspItem::getDataSource, InspConstants.SOURCE_MANUAL)
                        .set(InspItem::getCollectionStrategy, InspConstants.COLLECTION_EDITABLE)
                        .set(InspItem::getVersionNo, nextItemVersion)
                        .set(InspItem::getUpdateBy, op.getOperatorId())
                        .set(InspItem::getUpdateTime, now));
                item.setVersionNo(nextItemVersion);
            } else {
                item = new InspItem();
                item.setItemCode(numberGenerator.next(InspConstants.NUMBER_ITEM, null));
                item.setItemName(itemName);
                item.setBusinessDomain(domain);
                item.setItemUsage(InspConstants.USAGE_INSPECTION);
                item.setDataType(dataType);
                item.setDataSource(InspConstants.SOURCE_MANUAL);
                item.setCollectionStrategy(InspConstants.COLLECTION_EDITABLE);
                item.setUnit(unit);
                item.setFieldConfig(fieldConfig);
                item.setIsRequired(required);
                item.setAllowNa(0);
                item.setRequireRemarkOnAbnormal(0);
                item.setRequirePhotoOnAbnormal(requirePhoto);
                item.setSortNo(sortNo);
                item.setStatus(InspConstants.STATUS_ACTIVE);
                item.setVersionNo(1);
                item.setCreateBy(op.getOperatorId());
                item.setCreateTime(now);
                item.setUpdateBy(op.getOperatorId());
                item.setUpdateTime(now);
                itemMapper.insert(item);
                keptItemIds.add(item.getId());
            }
            replaceStandardItemOptionsAndRules(item, itemType, input, op, now);
            InspTemplateItem existingLink = linkByItemId.get(item.getId());
            if (existingLink == null) {
                InspTemplateItem row = new InspTemplateItem();
                row.setTemplateId(template.getId());
                row.setItemId(item.getId());
                row.setItemVersionNo(item.getVersionNo());
                row.setSortNo(sortNo);
                row.setIsRequired(required);
                row.setAllowNa(0);
                row.setRequirePhoto(requirePhoto);
                row.setRequireRemark(0);
                row.setCreateBy(op.getOperatorId());
                row.setCreateTime(now);
                row.setUpdateBy(op.getOperatorId());
                row.setUpdateTime(now);
                templateItemMapper.insert(row);
            } else {
                templateItemMapper.update(null, Wrappers.<InspTemplateItem>lambdaUpdate()
                        .eq(InspTemplateItem::getId, existingLink.getId())
                        .set(InspTemplateItem::getItemVersionNo, item.getVersionNo())
                        .set(InspTemplateItem::getSortNo, sortNo)
                        .set(InspTemplateItem::getIsRequired, required)
                        .set(InspTemplateItem::getAllowNa, 0)
                        .set(InspTemplateItem::getRequirePhoto, requirePhoto)
                        .set(InspTemplateItem::getRequireRemark, 0)
                        .set(InspTemplateItem::getUpdateBy, op.getOperatorId())
                        .set(InspTemplateItem::getUpdateTime, now));
            }
        }
        for (InspTemplateItem oldLink : existingLinks) {
            if (keptItemIds.contains(oldLink.getItemId())) continue;
            templateItemMapper.deleteById(oldLink.getId());
            Long otherRefs = templateItemMapper.selectCount(Wrappers.<InspTemplateItem>lambdaQuery()
                    .eq(InspTemplateItem::getItemId, oldLink.getItemId()));
            if (otherRefs == null || otherRefs == 0) {
                optionMapper.delete(Wrappers.<InspItemOption>lambdaQuery().eq(InspItemOption::getItemId, oldLink.getItemId()));
                ruleMapper.delete(Wrappers.<InspItemRule>lambdaQuery().eq(InspItemRule::getItemId, oldLink.getItemId()));
                itemMapper.deleteById(oldLink.getItemId());
            }
        }
    }

    private String dataTypeOf(String itemType) {
        switch (itemType) {
            case "NUMBER":
                return InspConstants.DATA_TYPE_NUMBER;
            case "BOOLEAN":
                return InspConstants.DATA_TYPE_BOOLEAN;
            case "SELECT":
                return InspConstants.DATA_TYPE_SINGLE_SELECT;
            case "DATETIME":
                return InspConstants.DATA_TYPE_DATETIME;
            case "IMAGE":
                return InspConstants.DATA_TYPE_FILE;
            case "TEXT":
            case "REMARK":
            default:
                return InspConstants.DATA_TYPE_TEXT;
        }
    }

    private int clampInt(Integer value, int defaultValue, int min, int max, String message) {
        if (value == null) return defaultValue;
        if (value < min || value > max) throw new ServiceException(message);
        return value;
    }

    private String fieldConfigJson(String itemType, InspStandardItemInput input) {
        Map<String, Object> cfg = new LinkedHashMap<>();
        switch (itemType) {
            case "TEXT":
                cfg.put("maxLength", clampInt(input.getMaxLength(), 200, 1, 2000, "文本最大长度应在 1~2000 之间"));
                break;
            case "REMARK":
                cfg.put("multiline", true);
                cfg.put("maxLength", clampInt(input.getMaxLength(), 500, 1, 5000, "多行文本最大长度应在 1~5000 之间"));
                break;
            case "NUMBER":
                if (input.getPrecision() != null) {
                    if (input.getPrecision() < 0 || input.getPrecision() > 6) {
                        throw new ServiceException("数值精度应在 0~6 之间");
                    }
                    cfg.put("precision", input.getPrecision());
                }
                if (StringUtils.hasText(input.getUnit())) cfg.put("unit", input.getUnit().trim());
                break;
            case "BOOLEAN": {
                String trueLabel = support.firstNonBlank(input.getTrueLabel(), "正常");
                String falseLabel = support.firstNonBlank(input.getFalseLabel(), "异常");
                if (trueLabel.length() > 32 || falseLabel.length() > 32) {
                    throw new ServiceException("正常/异常标签不能超过 32 字");
                }
                if (trueLabel.equals(falseLabel)) {
                    throw new ServiceException("正常标签与异常标签不能相同");
                }
                cfg.put("trueLabel", trueLabel);
                cfg.put("falseLabel", falseLabel);
                break;
            }
            case "IMAGE":
                cfg.put("maxCount", clampInt(input.getMaxCount(), 4, 1, 9, "照片最大张数应在 1~9 之间"));
                cfg.put("accept", "image/*");
                break;
            default:
                return null;
        }
        return cfg.isEmpty() ? null : support.toJson(cfg);
    }

    private void replaceStandardItemOptionsAndRules(InspItem item, String itemType, InspStandardItemInput input,
                                                    OperatorContext op, LocalDateTime now) {
        optionMapper.delete(Wrappers.<InspItemOption>lambdaQuery().eq(InspItemOption::getItemId, item.getId()));
        ruleMapper.delete(Wrappers.<InspItemRule>lambdaQuery().eq(InspItemRule::getItemId, item.getId()));
        if ("SELECT".equals(itemType)) {
            List<InspStandardOptionInput> options = input.getOptions();
            if (options == null || options.stream().allMatch(Objects::isNull)) {
                throw new ServiceException("巡检项「" + item.getItemName() + "」至少需要一个选项");
            }
            int idx = 0;
            for (InspStandardOptionInput o : options) {
                if (o == null) continue;
                idx++;
                String label = support.requireText(o.getOptionLabel(), "选项名称", 128);
                InspItemOption row = new InspItemOption();
                row.setItemId(item.getId());
                row.setOptionCode("O" + idx);
                row.setOptionLabel(label);
                row.setOptionValue(support.firstNonBlank(o.getOptionValue(), label));
                row.setIsAbnormal(support.flag(o.getIsAbnormal(), 0, "是否异常选项"));
                row.setIsDefault(support.flag(o.getIsDefault(), 0, "是否默认选项"));
                row.setSortNo(o.getSortNo() == null ? idx : o.getSortNo());
                row.setStatus(InspConstants.STATUS_ACTIVE);
                row.setCreateBy(op.getOperatorId());
                row.setCreateTime(now);
                row.setUpdateBy(op.getOperatorId());
                row.setUpdateTime(now);
                optionMapper.insert(row);
            }
        } else if ("NUMBER".equals(itemType)) {
            BigDecimal min = input.getMinValue();
            BigDecimal max = input.getMaxValue();
            if (min != null && max != null && min.compareTo(max) > 0) {
                throw new ServiceException("巡检项「" + item.getItemName() + "」最小值不能大于最大值");
            }
            if (min != null || max != null) {
                Map<String, Object> expr = new LinkedHashMap<>();
                if (min != null) expr.put("min", min);
                if (max != null) expr.put("max", max);
                expr.put("minInclusive", true);
                expr.put("maxInclusive", true);
                InspItemRule rule = new InspItemRule();
                rule.setItemId(item.getId());
                rule.setRuleCode("STD_NUMBER");
                rule.setRuleName("数值范围");
                rule.setRuleType(InspConstants.RULE_NUMBER);
                rule.setRuleExpression(support.toJson(expr));
                rule.setResultLevel(InspConstants.LEVEL_MEDIUM);
                rule.setPriorityNo(100);
                rule.setEnabled(1);
                rule.setCreateBy(op.getOperatorId());
                rule.setCreateTime(now);
                rule.setUpdateBy(op.getOperatorId());
                rule.setUpdateTime(now);
                ruleMapper.insert(rule);
            }
        } else if ("BOOLEAN".equals(itemType)) {
            String falseLabel = support.firstNonBlank(input.getFalseLabel(), "异常");
            InspItemRule rule = new InspItemRule();
            rule.setItemId(item.getId());
            rule.setRuleCode("STD_BOOLEAN");
            rule.setRuleName("异常判定");
            rule.setRuleType(InspConstants.RULE_OPTION);
            rule.setRuleExpression(support.toJson(Map.of("abnormalValues", List.of(falseLabel))));
            rule.setResultLevel(InspConstants.LEVEL_MEDIUM);
            rule.setPriorityNo(100);
            rule.setEnabled(1);
            rule.setCreateBy(op.getOperatorId());
            rule.setCreateTime(now);
            rule.setUpdateBy(op.getOperatorId());
            rule.setUpdateTime(now);
            ruleMapper.insert(rule);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplate(Long id) {
        InspTemplate template = requireTemplate(id);
        if (!InspConstants.TEMPLATE_DRAFT.equals(template.getStatus())) {
            throw new ServiceException("仅草稿状态的巡检标准可以删除");
        }
        if (templateReferenced(id)) {
            throw new ServiceException("巡检标准已被巡检计划引用，不能删除");
        }
        Long objUsed = objectConfigMapper.selectCount(Wrappers.<InspObjectConfig>lambdaQuery()
                .eq(InspObjectConfig::getTemplateId, id));
        if (objUsed != null && objUsed > 0) {
            throw new ServiceException("巡检标准已被对象配置引用，不能删除");
        }
        List<InspTemplateItem> links = templateItemMapper.selectList(Wrappers.<InspTemplateItem>lambdaQuery()
                .eq(InspTemplateItem::getTemplateId, id));
        templateItemMapper.delete(Wrappers.<InspTemplateItem>lambdaQuery().eq(InspTemplateItem::getTemplateId, id));
        for (InspTemplateItem link : links) {
            Long otherRefs = templateItemMapper.selectCount(Wrappers.<InspTemplateItem>lambdaQuery()
                    .eq(InspTemplateItem::getItemId, link.getItemId()));
            if (otherRefs == null || otherRefs == 0) {
                optionMapper.delete(Wrappers.<InspItemOption>lambdaQuery().eq(InspItemOption::getItemId, link.getItemId()));
                ruleMapper.delete(Wrappers.<InspItemRule>lambdaQuery().eq(InspItemRule::getItemId, link.getItemId()));
                itemMapper.deleteById(link.getItemId());
            }
        }
        templateMapper.deleteById(id);
    }

    // ------------------------------------------------------------ 业务对象配置

    public IPage<InspObjectConfig> pageObjectConfigs(Integer pageNum, Integer pageSize, String businessDomain,
                                                     String itemUsage, String objectType, String keyword) {
        return objectConfigMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspObjectConfig>lambdaQuery()
                        .eq(StringUtils.hasText(businessDomain), InspObjectConfig::getBusinessDomain, support.upper(businessDomain))
                        .eq(StringUtils.hasText(itemUsage), InspObjectConfig::getItemUsage, support.upper(itemUsage))
                        .eq(StringUtils.hasText(objectType), InspObjectConfig::getObjectType, support.upper(objectType))
                        .and(StringUtils.hasText(keyword), w -> w.like(InspObjectConfig::getObjectNameSnapshot, keyword.trim())
                                .or().like(InspObjectConfig::getObjectCodeSnapshot, keyword.trim()))
                        .orderByDesc(InspObjectConfig::getId));
    }

    public InspObjectConfig requireObjectConfig(Long id) {
        InspObjectConfig config = id == null ? null : objectConfigMapper.selectById(id);
        if (config == null) {
            throw new ServiceException("对象检查配置不存在：" + id);
        }
        return config;
    }

    public Map<String, Object> objectConfigDetail(Long id) {
        InspObjectConfig config = requireObjectConfig(id);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("config", config);
        detail.put("items", objectItemMapper.selectList(Wrappers.<InspObjectItem>lambdaQuery()
                .eq(InspObjectItem::getObjectConfigId, id).orderByAsc(InspObjectItem::getSortNo)));
        return detail;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspObjectConfig createObjectConfig(InspObjectConfig input) {
        if (input == null) throw new ServiceException("对象配置不能为空");
        OperatorContext op = operator();
        String domain = support.requireEnum(input.getBusinessDomain(), InspConstants.DOMAINS, "业务域");
        String usage = support.requireEnum(input.getItemUsage(), InspConstants.ITEM_USAGES, "项目用途");
        String type = support.requireEnum(input.getObjectType(), InspConstants.OBJECT_TYPES, "对象类型");
        InspObjectRow row = objectPort.requireObject(type, input.getObjectId());
 Long dup = objectConfigMapper.selectCount(Wrappers.<InspObjectConfig>lambdaQuery()
                .eq(InspObjectConfig::getBusinessDomain, domain)
                .eq(InspObjectConfig::getItemUsage, usage)
                .eq(InspObjectConfig::getObjectType, type)
                .eq(InspObjectConfig::getObjectId, input.getObjectId()));
        if (dup != null && dup > 0) {
            throw new ServiceException("该对象已存在相同业务域与用途的检查配置");
        }
        InspObjectConfig config = new InspObjectConfig();
        config.setBusinessDomain(domain);
        config.setItemUsage(usage);
        config.setObjectType(type);
        config.setObjectId(input.getObjectId());
        config.setObjectCodeSnapshot(row.getCode());
        config.setObjectNameSnapshot(row.getName());
        config.setTemplateId(input.getTemplateId());
        if (input.getTemplateId() != null) requireTemplate(input.getTemplateId());
        config.setConfigSource(support.normalizeEnum(input.getConfigSource(), InspConstants.CONFIG_SOURCES, "配置来源",
                input.getTemplateId() == null ? InspConstants.CONFIG_CUSTOM : InspConstants.CONFIG_OBJECT));
        config.setEnabled(support.flag(input.getEnabled(), 1, "是否启用"));
        config.setEffectiveFrom(input.getEffectiveFrom());
        config.setEffectiveTo(input.getEffectiveTo());
        if (config.getEffectiveFrom() != null && config.getEffectiveTo() != null
                && config.getEffectiveTo().isBefore(config.getEffectiveFrom())) {
            throw new ServiceException("失效日期不能早于生效日期");
        }
        config.setRemark(support.text(input.getRemark(), "备注", 500));
        config.setCreateBy(op.getOperatorId());
        config.setCreateTime(now());
        config.setUpdateBy(op.getOperatorId());
        config.setUpdateTime(config.getCreateTime());
        objectConfigMapper.insert(config);
        return config;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspObjectConfig updateObjectConfig(Long id, InspObjectConfig input) {
        InspObjectConfig existing = requireObjectConfig(id);
        if (input == null) throw new ServiceException("对象配置不能为空");
        OperatorContext op = operator();
        InspObjectConfig config = new InspObjectConfig();
        config.setId(id);
        if (input.getTemplateId() != null) {
            requireTemplate(input.getTemplateId());
            config.setTemplateId(input.getTemplateId());
        }
        config.setConfigSource(input.getConfigSource() == null ? null
                : support.normalizeEnum(input.getConfigSource(), InspConstants.CONFIG_SOURCES, "配置来源", existing.getConfigSource()));
        config.setEnabled(input.getEnabled() == null ? null : support.flag(input.getEnabled(), "是否启用"));
        config.setEffectiveFrom(input.getEffectiveFrom());
        config.setEffectiveTo(input.getEffectiveTo());
        config.setRemark(support.text(input.getRemark(), "备注", 500));
        config.setUpdateBy(op.getOperatorId());
        config.setUpdateTime(now());
        objectConfigMapper.updateById(config);
        return requireObjectConfig(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteObjectConfig(Long id) {
        requireObjectConfig(id);
        objectItemMapper.delete(Wrappers.<InspObjectItem>lambdaQuery().eq(InspObjectItem::getObjectConfigId, id));
        objectConfigMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceObjectItems(Long objectConfigId, List<InspObjectItem> inputs) {
        requireObjectConfig(objectConfigId);
        OperatorContext op = operator();
        LocalDateTime now = now();
        objectItemMapper.delete(Wrappers.<InspObjectItem>lambdaQuery().eq(InspObjectItem::getObjectConfigId, objectConfigId));
        Set<Long> seen = new HashSet<>();
        for (InspObjectItem input : inputs == null ? List.<InspObjectItem>of() : inputs) {
            if (input == null) continue;
            InspItem item = requireItem(input.getItemId());
            if (!seen.add(item.getId())) throw new ServiceException("对象配置项目重复：" + item.getItemName());
            InspObjectItem row = new InspObjectItem();
            row.setObjectConfigId(objectConfigId);
            row.setItemId(item.getId());
            row.setConfigAction(support.normalizeEnum(input.getConfigAction(), InspConstants.CONFIG_ACTIONS, "配置动作",
                    InspConstants.ACTION_ADD));
            row.setSortNo(input.getSortNo() == null ? 0 : input.getSortNo());
            row.setIsRequired(support.flag(input.getIsRequired(), item.getIsRequired() == null ? 1 : item.getIsRequired(), "是否必填"));
            row.setAllowNa(support.flag(input.getAllowNa(), item.getAllowNa() == null ? 0 : item.getAllowNa(), "是否允许不适用"));
            row.setRequirePhoto(support.flag(input.getRequirePhoto(), 0, "是否要求照片"));
            row.setRequireRemark(support.flag(input.getRequireRemark(), 0, "是否要求备注"));
            row.setItemOverride(support.normalizeJson(input.getItemOverride(), "项目覆盖配置", 8000));
            row.setCreateBy(op.getOperatorId());
            row.setCreateTime(now);
            row.setUpdateBy(op.getOperatorId());
            row.setUpdateTime(now);
            objectItemMapper.insert(row);
        }
    }

    /** 当前日期命中的对象配置（同域同用途同对象，启用且生效）。 */
    public InspObjectConfig findActiveObjectConfig(String domain, String usage, String objectType, Long objectId, LocalDate date) {
        List<InspObjectConfig> list = objectConfigMapper.selectList(Wrappers.<InspObjectConfig>lambdaQuery()
                .eq(InspObjectConfig::getBusinessDomain, domain)
                .eq(InspObjectConfig::getItemUsage, usage)
                .eq(InspObjectConfig::getObjectType, objectType)
                .eq(InspObjectConfig::getObjectId, objectId)
                .eq(InspObjectConfig::getEnabled, 1)
                .orderByDesc(InspObjectConfig::getId));
        LocalDate day = date == null ? LocalDate.now() : date;
        for (InspObjectConfig config : list) {
            if (config.getEffectiveFrom() != null && day.isBefore(config.getEffectiveFrom())) continue;
            if (config.getEffectiveTo() != null && day.isAfter(config.getEffectiveTo())) continue;
            return config;
        }
        return null;
    }
}
