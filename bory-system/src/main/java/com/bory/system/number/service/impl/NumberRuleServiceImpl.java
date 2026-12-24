package com.bory.system.number.service.impl;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.Constants;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.NumberRule;
import com.bory.system.number.domain.NumberRuleSegment;
import com.bory.system.number.dto.NumberCondition;
import com.bory.system.number.dto.NumberConditionConfig;
import com.bory.system.number.dto.NumberPreviewRequest;
import com.bory.system.number.dto.NumberRuleDesign;
import com.bory.system.number.dto.NumberScopeFields;
import com.bory.system.number.engine.NumberConditionEvaluator;
import com.bory.system.number.engine.NumberFieldCatalog;
import com.bory.system.number.enums.NumberResetType;
import com.bory.system.number.enums.NumberRuleStatus;
import com.bory.system.number.enums.NumberSegmentType;
import com.bory.system.number.enums.NumberSequenceScope;
import com.bory.system.number.mapper.NumberRuleMapper;
import com.bory.system.number.mapper.NumberRuleSegmentMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.number.service.INumberRuleService;
import com.bory.common.json.BoryJson;
import tools.jackson.core.type.TypeReference;

/**
 * 统一业务编码规则 维护服务实现
 * <p>
 * 校验口径集中在 {@link #validateRule}：保存草稿与发布共用同一套判据，
 * 避免「保存能过、发号才炸」的两处口径。已发布/停用版本默认冻结，
 * 仅管理员可直接修订（纠错或紧急调整），其他用户请复制为新版本。
 *
 * @author bory
 */
@Service
public class NumberRuleServiceImpl implements INumberRuleService
{
    private static final Logger log = LoggerFactory.getLogger(NumberRuleServiceImpl.class);

    /** 规则标识：字母开头，字母/数字/下划线 */
    private static final Pattern RULE_CODE_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{1,63}$");

    /** 业务类型：字母开头，字母/数字/下划线 */
    private static final Pattern BUSINESS_TYPE_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{1,63}$");

    /** 流水位数上限：与 NumberSequenceAllocator 保持一致 */
    private static final int MAX_SEQUENCE_LENGTH = 18;

    private static final int MAX_TEXT_LENGTH = 50;

    private static final int MAX_SEPARATOR_LENGTH = 10;

    @Autowired
    private NumberRuleMapper ruleMapper;

    @Autowired
    private NumberRuleSegmentMapper segmentMapper;

    @Autowired
    private NumberConditionEvaluator conditionEvaluator;

    @Autowired
    private NumberFieldCatalog fieldCatalog;

    @Autowired
    private BusinessNumberService businessNumberService;

    /**
     * {@inheritDoc}
     */
    @Override
    public IPage<NumberRule> selectRulePage(Page<NumberRule> page, NumberRule rule)
    {
        page.setRecords(ruleMapper.selectRulePage(page, rule).getRecords());
        return page;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public NumberRule selectRuleById(Long id)
    {
        return ruleMapper.selectById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<NumberRuleSegment> selectSegmentsByRuleId(Long ruleId)
    {
        return segmentMapper.selectByRuleId(ruleId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<NumberRule> selectVersionsByRuleCode(String ruleCode)
    {
        if (StringUtils.isBlank(ruleCode))
        {
            throw new ServiceException("规则标识不能为空");
        }
        LambdaQueryWrapper<NumberRule> query = new LambdaQueryWrapper<>();
        query.eq(NumberRule::getRuleCode, ruleCode.trim())
                .orderByDesc(NumberRule::getVersion);
        return ruleMapper.selectList(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String preview(NumberPreviewRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("预览请求不能为空");
        }
        // 设计器未保存的规则优先：支持「改到一半先看效果」
        if (request.getRule() != null)
        {
            return businessNumberService.previewDraft(request.getRule(), request.getSegments(), request.getContext());
        }
        return businessNumberService.preview(request.getRuleCode(), request.getContext());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int saveDraft(NumberRuleDesign design)
    {
        validateRule(design);
        NumberRule rule = design.getRule();
        applyDefaults(rule);
        List<NumberRuleSegment> segments = normalizeSegments(design.getSegments());

        if (rule.getId() == null)
        {
            // 新增：版本号在同标识下自增，不再复用旧版本号
            Integer maxVersion = ruleMapper.selectMaxVersion(rule.getRuleCode());
            rule.setVersion(maxVersion == null ? Integer.valueOf(1) : Integer.valueOf(maxVersion.intValue() + 1));
            rule.setStatus(NumberRuleStatus.DRAFT.getCode());
            int rows = ruleMapper.insert(rule);
            saveSegments(rule.getId(), segments);
            return rows;
        }

        NumberRule existing = ruleMapper.selectById(rule.getId());
        if (existing == null)
        {
            throw new ServiceException("规则不存在或已删除");
        }
        if (!NumberRuleStatus.DRAFT.getCode().equals(existing.getStatus()))
        {
            // 已发布/停用版本默认冻结（历史单号可溯源）；管理员可直接修订，用于纠错或紧急调整
            if (!isAdminOperator())
            {
                throw new ServiceException(String.format("规则【%s】V%d 已发布/停用，仅管理员可直接修改，其他用户请先复制为新版本",
                        existing.getRuleCode(), existing.getVersion()));
            }
        }
        // 规则标识与版本是稳定身份，不允许在草稿上改写
        rule.setRuleCode(existing.getRuleCode());
        rule.setVersion(existing.getVersion());
        rule.setStatus(existing.getStatus());

        // 可清空的字段必须显式 set：MP 默认忽略 null，会把「清空生效时间」静默变成「保持原值」
        LambdaUpdateWrapper<NumberRule> update = new LambdaUpdateWrapper<>();
        update.eq(NumberRule::getId, existing.getId())
                .set(NumberRule::getConditionConfig, rule.getConditionConfig())
                .set(NumberRule::getScopeFields, rule.getScopeFields())
                .set(NumberRule::getSequenceMax, rule.getSequenceMax())
                .set(NumberRule::getEffectiveTime, rule.getEffectiveTime())
                .set(NumberRule::getExpireTime, rule.getExpireTime());
        rule.setConditionConfig(null);
        rule.setScopeFields(null);
        rule.setSequenceMax(null);
        rule.setEffectiveTime(null);
        rule.setExpireTime(null);

        int rows = ruleMapper.update(rule, update);
        segmentMapper.deleteByRuleId(existing.getId());
        saveSegments(existing.getId(), segments);
        return rows;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteDraft(Long id)
    {
        NumberRule rule = requireRule(id);
        if (!NumberRuleStatus.DRAFT.getCode().equals(rule.getStatus()))
        {
            throw new ServiceException(String.format("规则【%s】V%d 不是草稿，历史版本不允许删除",
                    rule.getRuleCode(), rule.getVersion()));
        }
        segmentMapper.deleteByRuleId(id);
        return ruleMapper.deleteById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long copyRule(Long id)
    {
        NumberRule source = requireRule(id);
        Integer maxVersion = ruleMapper.selectMaxVersion(source.getRuleCode());
        NumberRule draft = new NumberRule();
        draft.setRuleCode(source.getRuleCode());
        draft.setRuleName(source.getRuleName());
        draft.setBusinessType(source.getBusinessType());
        draft.setVersion(maxVersion == null ? Integer.valueOf(1) : Integer.valueOf(maxVersion.intValue() + 1));
        draft.setPriority(source.getPriority());
        draft.setConditionConfig(source.getConditionConfig());
        draft.setResetType(source.getResetType());
        draft.setSequenceScope(source.getSequenceScope());
        draft.setScopeFields(source.getScopeFields());
        draft.setSequenceStart(source.getSequenceStart());
        draft.setSequenceStep(source.getSequenceStep());
        draft.setSequenceLength(source.getSequenceLength());
        draft.setSequenceMax(source.getSequenceMax());
        draft.setOverflowPolicy(source.getOverflowPolicy());
        draft.setEffectiveTime(source.getEffectiveTime());
        draft.setExpireTime(source.getExpireTime());
        draft.setStatus(NumberRuleStatus.DRAFT.getCode());
        draft.setRemark(source.getRemark());
        ruleMapper.insert(draft);

        List<NumberRuleSegment> copied = new ArrayList<>();
        for (NumberRuleSegment segment : segmentMapper.selectByRuleId(id))
        {
            NumberRuleSegment target = new NumberRuleSegment();
            target.setSegmentCode(segment.getSegmentCode());
            target.setSegmentName(segment.getSegmentName());
            target.setSegmentType(segment.getSegmentType());
            target.setSegmentValue(segment.getSegmentValue());
            target.setSourceField(segment.getSourceField());
            target.setFormatPattern(segment.getFormatPattern());
            target.setMappingConfig(segment.getMappingConfig());
            target.setSegmentOrder(segment.getSegmentOrder());
            target.setEnabled(segment.getEnabled());
            target.setRemark(segment.getRemark());
            copied.add(target);
        }
        if (!copied.isEmpty())
        {
            saveSegments(draft.getId(), normalizeSegments(copied));
        }
        return draft.getId();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int publish(Long id)
    {
        NumberRule rule = requireRule(id);
        if (!NumberRuleStatus.DRAFT.getCode().equals(rule.getStatus()))
        {
            throw new ServiceException(String.format("规则【%s】V%d 不是草稿，只能发布草稿版本",
                    rule.getRuleCode(), rule.getVersion()));
        }
        NumberRuleDesign design = new NumberRuleDesign();
        design.setRule(rule);
        design.setSegments(segmentMapper.selectByRuleId(id));
        validateRule(design);

        rule.setStatus(NumberRuleStatus.ENABLED.getCode());
        int rows = ruleMapper.updateById(rule);
        // 新版本接管：同族其他启用版本停用，历史版本行与流水行原样保留
        ruleMapper.disableOtherVersions(rule.getRuleCode(), rule.getId());
        return rows;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int disable(Long id)
    {
        NumberRule rule = requireRule(id);
        if (!NumberRuleStatus.ENABLED.getCode().equals(rule.getStatus()))
        {
            throw new ServiceException(String.format("规则【%s】V%d 不是启用状态，无需停用",
                    rule.getRuleCode(), rule.getVersion()));
        }
        NumberRule update = new NumberRule();
        update.setId(id);
        update.setStatus(NumberRuleStatus.DISABLED.getCode());
        return ruleMapper.updateById(update);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void validateRule(NumberRuleDesign design)
    {
        if (design == null || design.getRule() == null)
        {
            throw new ServiceException("规则信息不能为空");
        }
        NumberRule rule = design.getRule();
        String ruleCode = StringUtils.trimToEmpty(rule.getRuleCode());
        if (StringUtils.isEmpty(ruleCode))
        {
            throw new ServiceException("规则标识不能为空");
        }
        if (!RULE_CODE_PATTERN.matcher(ruleCode).matches())
        {
            throw new ServiceException(String.format("规则标识【%s】不合法：字母开头，仅允许字母/数字/下划线，长度 2~64",
                    ruleCode));
        }
        if (StringUtils.isBlank(rule.getRuleName()))
        {
            throw new ServiceException("规则名称不能为空");
        }
        if (rule.getRuleName().trim().length() > 100)
        {
            throw new ServiceException("规则名称不能超过 100 字符");
        }
        String businessType = StringUtils.trimToEmpty(rule.getBusinessType());
        if (StringUtils.isEmpty(businessType))
        {
            throw new ServiceException("业务类型不能为空");
        }
        if (!BUSINESS_TYPE_PATTERN.matcher(businessType).matches())
        {
            throw new ServiceException(String.format("业务类型【%s】不合法：字母开头，仅允许字母/数字/下划线", businessType));
        }
        if (rule.getPriority() != null && rule.getPriority().intValue() < 0)
        {
            throw new ServiceException("优先级不能为负数");
        }

        // 重置周期与流水范围
        NumberResetType resetType = NumberResetType.fromCode(rule.getResetType());
        if (resetType == null)
        {
            throw new ServiceException(String.format("重置周期【%s】非法，仅支持 NEVER/DAILY/MONTHLY/YEARLY",
                    rule.getResetType()));
        }
        NumberSequenceScope scope = NumberSequenceScope.fromCode(rule.getSequenceScope());
        if (scope == null)
        {
            throw new ServiceException(String.format("流水范围【%s】非法，仅支持 GLOBAL/COMPANY/SITE/CATEGORY/CUSTOM",
                    rule.getSequenceScope()));
        }

        // 条件与范围字段必须来自字段目录
        conditionEvaluator.validate(rule.getConditionConfig());
        validateConditionFields(businessType, rule.getConditionConfig());
        validateScopeFields(businessType, scope, rule.getScopeFields());

        // 流水参数
        if (rule.getSequenceStart() != null && rule.getSequenceStart().longValue() < 1)
        {
            throw new ServiceException("流水起始值必须 >= 1");
        }
        if (rule.getSequenceStep() != null && rule.getSequenceStep().intValue() < 1)
        {
            throw new ServiceException("流水递增步长必须 >= 1");
        }
        if (rule.getSequenceLength() != null
                && (rule.getSequenceLength().intValue() < 1 || rule.getSequenceLength().intValue() > MAX_SEQUENCE_LENGTH))
        {
            throw new ServiceException(String.format("流水位数必须在 1~%d 之间", MAX_SEQUENCE_LENGTH));
        }
        if (rule.getSequenceMax() != null && rule.getSequenceStart() != null
                && rule.getSequenceMax().longValue() < rule.getSequenceStart().longValue())
        {
            throw new ServiceException("流水最大值不能小于起始值");
        }
        String overflow = StringUtils.trimToEmpty(rule.getOverflowPolicy());
        if (StringUtils.isNotEmpty(overflow) && !"ERROR".equalsIgnoreCase(overflow)
                && !"EXPAND".equalsIgnoreCase(overflow))
        {
            throw new ServiceException(String.format("超长处理方式【%s】非法，仅支持 ERROR/EXPAND", rule.getOverflowPolicy()));
        }
        if (rule.getEffectiveTime() != null && rule.getExpireTime() != null
                && !rule.getExpireTime().after(rule.getEffectiveTime()))
        {
            throw new ServiceException("失效时间必须晚于生效时间");
        }

        // 片段
        List<NumberRuleSegment> segments = design.getSegments();
        if (segments == null || segments.isEmpty())
        {
            throw new ServiceException("编码片段不能为空");
        }
        Set<String> codes = new HashSet<>();
        Set<Integer> orders = new HashSet<>();
        int sequenceCount = 0;
        for (int i = 0; i < segments.size(); i++)
        {
            NumberRuleSegment segment = segments.get(i);
            if (segment == null)
            {
                throw new ServiceException("编码片段不能为空行");
            }
            String segmentCode = StringUtils.trimToEmpty(segment.getSegmentCode());
            if (StringUtils.isEmpty(segmentCode))
            {
                throw new ServiceException("片段标识不能为空");
            }
            if (!codes.add(segmentCode))
            {
                throw new ServiceException(String.format("片段标识【%s】重复", segmentCode));
            }
            if (StringUtils.isBlank(segment.getSegmentName()))
            {
                throw new ServiceException(String.format("片段【%s】的名称不能为空", segmentCode));
            }
            NumberSegmentType type = NumberSegmentType.fromCode(segment.getSegmentType());
            if (type == null)
            {
                throw new ServiceException(String.format("片段【%s】的类型【%s】不受支持", segmentCode, segment.getSegmentType()));
            }
            int order = segment.getSegmentOrder() == null ? i + 1 : segment.getSegmentOrder().intValue();
            if (order < 1)
            {
                throw new ServiceException(String.format("片段【%s】的顺序必须 >= 1", segmentCode));
            }
            if (!orders.add(order))
            {
                throw new ServiceException(String.format("片段顺序【%d】重复", order));
            }
            if (type == NumberSegmentType.SEQUENCE)
            {
                sequenceCount++;
            }
            validateSegment(segment, type, businessType);
        }
        if (sequenceCount != 1)
        {
            throw new ServiceException("编码片段必须包含且只包含一个流水号（SEQUENCE）片段");
        }
        validateDateGranularity(resetType, segments);
        checkPriorityConflict(rule);
    }

    /**
     * 片段级校验：不同片段类型有不同必填项
     */
    private void validateSegment(NumberRuleSegment segment, NumberSegmentType type, String businessType)
    {
        String segmentName = segment.getSegmentName().trim();
        switch (type)
        {
            case FIXED:
                String fixed = segment.getSegmentValue();
                if (StringUtils.isBlank(fixed))
                {
                    throw new ServiceException(String.format("片段【%s】的固定文本不能为空", segmentName));
                }
                requirePlainText(fixed, "固定文本", segmentName, MAX_TEXT_LENGTH);
                break;
            case SEPARATOR:
                String separator = StringUtils.trimToEmpty(segment.getSegmentValue());
                if (StringUtils.isEmpty(separator))
                {
                    // 允许留空，按默认 "-" 渲染
                    break;
                }
                requirePlainText(separator, "分隔符", segmentName, MAX_SEPARATOR_LENGTH);
                break;
            case DATE:
                String pattern = StringUtils.trimToEmpty(segment.getFormatPattern());
                if (StringUtils.isEmpty(pattern))
                {
                    pattern = StringUtils.trimToEmpty(segment.getSegmentValue());
                }
                if (StringUtils.isEmpty(pattern))
                {
                    throw new ServiceException(String.format("片段【%s】未配置日期格式", segmentName));
                }
                try
                {
                    DateTimeFormatter.ofPattern(pattern);
                }
                catch (IllegalArgumentException e)
                {
                    throw new ServiceException(String.format("片段【%s】的日期格式【%s】不合法", segmentName, pattern));
                }
                if (dateGranularityRank(pattern) == 0)
                {
                    throw new ServiceException(String.format("片段【%s】的日期格式【%s】不包含 y/M/d 日期占位",
                            segmentName, pattern));
                }
                break;
            case COMPANY:
                requireCatalogField(segment, "companyCode", businessType);
                break;
            case SITE:
                requireCatalogField(segment, "siteCode", businessType);
                break;
            case DEPARTMENT:
                requireCatalogField(segment, "deptCode", businessType);
                break;
            case CATEGORY:
                requireCatalogField(segment, "categoryCode", businessType);
                validateMappingIfPresent(segment);
                break;
            case FIELD:
                requireCatalogField(segment, null, businessType);
                break;
            case MAPPING:
                requireCatalogField(segment, null, businessType);
                if (StringUtils.isBlank(segment.getMappingConfig()))
                {
                    throw new ServiceException(String.format("片段【%s】未配置映射关系", segmentName));
                }
                validateMappingIfPresent(segment);
                break;
            case SEQUENCE:
                // 流水参数在规则头上校验
                break;
            default:
                throw new ServiceException(String.format("片段类型【%s】不受支持", type));
        }
    }

    private void requirePlainText(String value, String label, String segmentName, int maxLength)
    {
        if (value.replaceAll("\\s+", "").isEmpty())
        {
            throw new ServiceException(String.format("片段【%s】的%s不能为空白", segmentName, label));
        }
        if (value.length() > maxLength)
        {
            throw new ServiceException(String.format("片段【%s】的%s不能超过 %d 字符", segmentName, label, maxLength));
        }
    }

    private void requireCatalogField(NumberRuleSegment segment, String defaultField, String businessType)
    {
        String field = StringUtils.trimToEmpty(segment.getSourceField());
        if (StringUtils.isEmpty(field))
        {
            field = defaultField;
        }
        if (StringUtils.isEmpty(field))
        {
            throw new ServiceException(String.format("片段【%s】未配置来源字段", segment.getSegmentName()));
        }
        if (!fieldCatalog.contains(businessType, field))
        {
            throw new ServiceException(String.format("片段【%s】的来源字段【%s】不在业务类型【%s】的字段目录内",
                    segment.getSegmentName(), field, businessType));
        }
    }

    private void validateMappingIfPresent(NumberRuleSegment segment)
    {
        String json = StringUtils.trimToEmpty(segment.getMappingConfig());
        if (StringUtils.isEmpty(json))
        {
            return;
        }
        Map<String, Object> mapping;
        try
        {
            mapping = BoryJson.wire().fromJson(json, new TypeReference<Map<String, Object>>() {});
        }
        catch (Exception e)
        {
            throw new ServiceException(String.format("片段【%s】的映射配置不是合法 JSON", segment.getSegmentName()));
        }
        if (mapping == null || mapping.isEmpty())
        {
            throw new ServiceException(String.format("片段【%s】的映射配置不能为空", segment.getSegmentName()));
        }
        for (Map.Entry<String, Object> entry : mapping.entrySet())
        {
            if (entry.getValue() == null || StringUtils.isBlank(String.valueOf(entry.getValue())))
            {
                throw new ServiceException(String.format("片段【%s】的映射键【%s】没有目标值",
                        segment.getSegmentName(), entry.getKey()));
            }
        }
    }

    /**
     * 条件字段必须来自字段目录（防止管理员写任意 Java 属性名）
     */
    private void validateConditionFields(String businessType, String conditionConfig)
    {
        NumberConditionConfig config = parseConditionConfig(conditionConfig);
        if (config == null || config.getConditions() == null)
        {
            return;
        }
        for (NumberCondition condition : config.getConditions())
        {
            if (!fieldCatalog.contains(businessType, condition.getField().trim()))
            {
                throw new ServiceException(String.format("条件字段【%s】不在业务类型【%s】的字段目录内",
                        condition.getField(), businessType));
            }
        }
    }

    /**
     * 流水范围字段：CUSTOM 必填；其余范围若显式配置也必须是目录内字段
     */
    private void validateScopeFields(String businessType, NumberSequenceScope scope, String scopeFieldsJson)
    {
        List<String> fields = parseScopeFieldNames(scopeFieldsJson);
        if (scope == NumberSequenceScope.CUSTOM && fields.isEmpty())
        {
            throw new ServiceException("流水范围为 CUSTOM 时必须配置范围字段");
        }
        for (String field : fields)
        {
            if (!fieldCatalog.contains(businessType, field))
            {
                throw new ServiceException(String.format("流水范围字段【%s】不在业务类型【%s】的字段目录内",
                        field, businessType));
            }
        }
    }

    /**
     * 日期片段粒度必须覆盖重置周期，否则跨周期必然重号：
     * 例如按月重置但编码只有 yyyy，次年同月会重新生成同一编码。
     */
    private void validateDateGranularity(NumberResetType resetType, List<NumberRuleSegment> segments)
    {
        int required = dateGranularityRank(resetType.getDatePattern());
        if (required == 0)
        {
            return;
        }
        int best = 0;
        for (NumberRuleSegment segment : segments)
        {
            if (NumberSegmentType.DATE != NumberSegmentType.fromCode(segment.getSegmentType()))
            {
                continue;
            }
            String pattern = StringUtils.trimToEmpty(segment.getFormatPattern());
            if (StringUtils.isEmpty(pattern))
            {
                pattern = StringUtils.trimToEmpty(segment.getSegmentValue());
            }
            best = Math.max(best, dateGranularityRank(pattern));
        }
        if (best == 0)
        {
            throw new ServiceException(String.format("重置周期为 %s 时编码必须包含日期片段，否则跨周期将生成重复编码",
                    resetType.name()));
        }
        if (best < required)
        {
            throw new ServiceException(String.format("日期片段粒度低于重置周期 %s，跨周期将生成重复编码",
                    resetType.name()));
        }
    }

    /**
     * 日期格式粒度：含 d=3、含 M=2、含 y=1，其它=0
     */
    private int dateGranularityRank(String pattern)
    {
        if (StringUtils.isEmpty(pattern))
        {
            return 0;
        }
        int rank = 0;
        for (int i = 0; i < pattern.length(); i++)
        {
            char c = pattern.charAt(i);
            if (c == 'd')
            {
                rank = Math.max(rank, 3);
            }
            else if (c == 'M')
            {
                rank = Math.max(rank, 2);
            }
            else if (c == 'y')
            {
                rank = Math.max(rank, 1);
            }
        }
        return rank;
    }

    /**
     * 同业务类型 + 同优先级的启用规则不允许条件完全重叠（同族新旧版本不算冲突，由发布接管）
     */
    private void checkPriorityConflict(NumberRule rule)
    {
        int priority = rule.getPriority() == null ? 100 : rule.getPriority().intValue();
        List<NumberRule> enabled = ruleMapper.selectEnabledByBusinessType(rule.getBusinessType().trim(), new Date());
        String current = normalizeCondition(rule.getConditionConfig());
        for (NumberRule other : enabled)
        {
            if (other.getRuleCode().equals(rule.getRuleCode()))
            {
                continue;
            }
            if (other.getPriority() == null || other.getPriority().intValue() != priority)
            {
                continue;
            }
            if (current.equals(normalizeCondition(other.getConditionConfig())))
            {
                throw new ServiceException(String.format(
                        "与已启用规则【%s】同优先级且条件完全重叠，请调整优先级或条件",
                        other.getRuleCode()));
            }
        }
    }

    /**
     * 条件规范化：操作符 + 排序后的 field|operator|value，用于判断两套条件是否等价。
     * value 段走 {@link NumberConditionEvaluator#canonicalValue(Object)}，与运行时匹配同源（N-218）；
     * field 段保持原文，因为上下文是按字段名精确取值的。
     */
    private String normalizeCondition(String conditionConfig)
    {
        NumberConditionConfig config = parseConditionConfig(conditionConfig);
        if (config == null || config.getConditions() == null || config.getConditions().isEmpty())
        {
            return "";
        }
        String operator = StringUtils.trimToEmpty(config.getOperator()).toUpperCase();
        if (StringUtils.isEmpty(operator))
        {
            operator = "AND";
        }
        List<String> parts = new ArrayList<>();
        for (NumberCondition condition : config.getConditions())
        {
            parts.add(StringUtils.trimToEmpty(condition.getField()) + "|"
                    + StringUtils.trimToEmpty(condition.getOperator()).toUpperCase() + "|"
                    + NumberConditionEvaluator.canonicalValue(condition.getValue()));
        }
        parts.sort(Comparator.naturalOrder());
        return operator + "#" + String.join("&", parts);
    }

    private NumberConditionConfig parseConditionConfig(String json)
    {
        if (StringUtils.isBlank(json))
        {
            return null;
        }
        try
        {
            return BoryJson.codec().fromJson(json, NumberConditionConfig.class);
        }
        catch (Exception e)
        {
            throw new ServiceException("规则条件配置不是合法的 JSON：" + e.getMessage());
        }
    }

    private List<String> parseScopeFieldNames(String json)
    {
        if (StringUtils.isBlank(json))
        {
            return List.of();
        }
        try
        {
            NumberScopeFields scopeFields = BoryJson.codec().fromJson(json, NumberScopeFields.class);
            if (scopeFields == null || scopeFields.getFields() == null)
            {
                return List.of();
            }
            return scopeFields.getFields().stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(StringUtils::isNotEmpty)
                    .toList();
        }
        catch (Exception e)
        {
            throw new ServiceException("流水范围字段配置不是合法的 JSON：" + e.getMessage());
        }
    }

    private void applyDefaults(NumberRule rule)
    {
        rule.setRuleCode(rule.getRuleCode().trim());
        rule.setRuleName(rule.getRuleName().trim());
        rule.setBusinessType(rule.getBusinessType().trim());
        if (StringUtils.isBlank(rule.getResetType()))
        {
            rule.setResetType(NumberResetType.MONTHLY.name());
        }
        if (StringUtils.isBlank(rule.getSequenceScope()))
        {
            rule.setSequenceScope(NumberSequenceScope.GLOBAL.name());
        }
        if (rule.getSequenceStart() == null)
        {
            rule.setSequenceStart(Long.valueOf(1L));
        }
        if (rule.getSequenceStep() == null)
        {
            rule.setSequenceStep(Integer.valueOf(1));
        }
        if (rule.getSequenceLength() == null)
        {
            rule.setSequenceLength(Integer.valueOf(4));
        }
        if (StringUtils.isBlank(rule.getOverflowPolicy()))
        {
            rule.setOverflowPolicy("ERROR");
        }
        if (rule.getPriority() == null)
        {
            rule.setPriority(Integer.valueOf(100));
        }
        rule.setResetType(rule.getResetType().trim().toUpperCase());
        rule.setSequenceScope(rule.getSequenceScope().trim().toUpperCase());
        rule.setOverflowPolicy(rule.getOverflowPolicy().trim().toUpperCase());
    }

    /**
     * 片段归一化：补雪花主键、补顺序、补启用标记；顺序以提交列表为默认
     */
    private List<NumberRuleSegment> normalizeSegments(List<NumberRuleSegment> segments)
    {
        List<NumberRuleSegment> result = new ArrayList<>(segments.size());
        int index = 0;
        for (NumberRuleSegment segment : segments)
        {
            index++;
            segment.setId(IdWorker.getId());
            segment.setSegmentCode(segment.getSegmentCode().trim());
            segment.setSegmentName(segment.getSegmentName().trim());
            segment.setSegmentType(segment.getSegmentType().trim().toUpperCase());
            if (segment.getSegmentOrder() == null)
            {
                segment.setSegmentOrder(Integer.valueOf(index));
            }
            if (segment.getEnabled() == null)
            {
                segment.setEnabled(Integer.valueOf(1));
            }
            result.add(segment);
        }
        return result;
    }

    private void saveSegments(Long ruleId, List<NumberRuleSegment> segments)
    {
        for (NumberRuleSegment segment : segments)
        {
            segment.setRuleId(ruleId);
        }
        if (!segments.isEmpty())
        {
            segmentMapper.batchInsert(segments);
        }
    }

    /**
     * 当前操作人是否管理员（超级管理员或 admin 角色）
     * <p>
     * 已发布/停用规则默认按版本冻结，仅管理员可直接修订；无登录上下文时按非管理员处理（失败即拒绝）。
     * </p>
     */
    private boolean isAdminOperator()
    {
        try
        {
            if (SecurityUtils.isAdmin())
            {
                return true;
            }
            LoginUser loginUser = SecurityUtils.getLoginUser();
            if (loginUser == null || loginUser.getUser() == null || loginUser.getUser().getRoles() == null)
            {
                return false;
            }
            for (Role role : loginUser.getUser().getRoles())
            {
                if (role != null && Constants.SUPER_ADMIN.equals(role.getRoleKey()))
                {
                    return true;
                }
            }
            return false;
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户角色失败，管理员判定按非管理员处理", e);
            return false;
        }
    }

    private NumberRule requireRule(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("规则主键不能为空");
        }
        NumberRule rule = ruleMapper.selectById(id);
        if (rule == null)
        {
            throw new ServiceException("规则不存在或已删除");
        }
        return rule;
    }
}
