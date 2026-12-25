package com.bory.system.service.impl;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.domain.CodeRule;
import com.bory.system.domain.CodeSequence;
import com.bory.system.mapper.CodeRuleMapper;
import com.bory.system.mapper.CodeSequenceMapper;
import com.bory.system.service.IBusinessCodeService;

/**
 * 业务编码中心 服务层实现（文档 §6.4 发号五步）
 * <p>
 * 前缀、日期格式、流水位数、重置周期全部读 sys_code_rule，Java 里不写死任何业务的拼号规则；
 * 规则改了什么只影响之后新生成的号，不回写历史单据。
 * 编码申请是业务写路径，所以它自己成簇：不挂在任何既有 ServiceImpl 上，业务模块注入
 * {@link IBusinessCodeService#generate(String)} 取号后再落自己的表。
 *
 * @author bory
 */
@Service
public class BusinessCodeServiceImpl extends ServiceImpl<CodeRuleMapper, CodeRule> implements IBusinessCodeService
{
    /** 重置周期：不分周期，全表只用一行流水 */
    private static final String RESET_NEVER = "NEVER";

    /** 重置周期：按年 */
    private static final String RESET_YEAR = "YEAR";

    /** 重置周期：按月 */
    private static final String RESET_MONTH = "MONTH";

    /** 重置周期：按日 */
    private static final String RESET_DAY = "DAY";

    /** 周期键：reset_type = NEVER 时流水行的 period_key */
    private static final String PERIOD_ALL = "ALL";

    /** 周期键的日期格式（只由 reset_type 决定，见 resolvePeriodKey） */
    private static final String PATTERN_YEAR = "yyyy";

    private static final String PATTERN_MONTH = "yyyyMM";

    private static final String PATTERN_DAY = "yyyyMMdd";

    /** 编码分隔符：示例格式 MAT-202611-00001（文档 §6.1）；方案没给它配列，就先当常量 */
    private static final String SEPARATOR = "-";

    /** 流水位数上限：Long 最大 19 位，留一位余量，避免位数配到 19 时递增溢出成负数 */
    private static final int MAX_SEQUENCE_LENGTH = 18;

    /** 流水表：发号只在本簇内部读写，不暴露给业务模块 */
    @Autowired
    private CodeSequenceMapper sequenceMapper;

    /**
     * 业务时区：与 spring.jackson.time-zone 同一份配置，避免接口下发的日期与 period_key 分属两天
     * （文档 §6.4「正式环境应明确时区、日期边界」）。
     */
    @Value("${spring.jackson.time-zone:GMT+8}")
    private String businessTimeZone;

    /**
     * 发号三件套（初始化 → 锁行 → 递增）整体在这一个事务里，同一数据源连接（文档 §6.5 末段）。
     * 事务传播用 REQUIRES_NEW（主控裁定，依据文档 §6.4 末段「通常建议不复用已发放编号，允许出现空号」）：
     * 单据保存失败时流水不回退，已发出的号不会被第二个单据拿到——否则「号已打印进附件/条码、单据却回滚」
     * 会让两张单同号，而且库里看不出来（前一张单根本没落库）。
     * 代价一：允许空号，流水不连续，属产品已接受项。
     * 代价二：必须**跨 bean 调用**才生效——同类内部 this.generate() 不过 Spring 代理，REQUIRES_NEW 会静默失效；
     * 外层业务事务已占一条连接，发号再占一条，连接池上限要按并发取号数放大（列入运行期核查项）。
     * FOR UPDATE 的行锁只持有到发号事务提交，不再随外层业务事务排队。
     */
    @Override
    @Transactional(rollbackFor = Exception.class, propagation = Propagation.REQUIRES_NEW)
    public String generate(String ruleCode)
    {
        CodeRule rule = loadEnabledRule(ruleCode);
        String resetType = normalizeResetType(rule);
        int sequenceLength = requireSequenceLength(rule);
        // 周期键与日期段共用同一个业务日：跨午夜取号时不能出现「锁 202611 的行、号上写 202612」
        LocalDate businessDay = businessDate(rule);
        String periodKey = resolvePeriodKey(rule, resetType, businessDay);
        String datePart = resolveDatePart(rule, resetType, periodKey, businessDay);

        // §6.4 第 3 步（前半）：初始化当期流水并直接取得排他锁。并发首取只有一个事务插得进去，
        // 其余走 ON DUPLICATE KEY UPDATE 等待排他锁，不再用 insert ignore 的共享锁升级（N-230）
        sequenceMapper.insertOrLockSequence(IdWorker.getId(), rule.getRuleCode(), periodKey);

        // §6.4 第 3 步（后半）：锁行取号。FOR UPDATE 把「同一规则 + 同一周期」的并发请求排成队，锁到事务结束才放
        CodeSequence sequence = sequenceMapper.selectSequenceForUpdate(rule.getRuleCode(), periodKey);
        if (StringUtils.isNull(sequence) || StringUtils.isNull(sequence.getCurrentValue()))
        {
            throw new ServiceException(String.format("编码规则【%s】周期【%s】的流水行不可用，请核对 sys_code_sequence",
                    rule.getRuleCode(), periodKey));
        }
        long nextValue = sequence.getCurrentValue().longValue() + 1L;

        // 位数溢出在这里拦：还没递增，抛出去之后初始化那行也随事务一起回掉，不留占位行
        String serial = formatSerial(rule, nextValue, sequenceLength);

        // §6.4 第 4 步：递增回写。号按已发出去算，提交后不再回收
        // 影响 0 行说明锁到的那行在锁间隙没了（人工清表/误删），此时号其实没占上，
        // 静默返回会让下一张单拿到同一个号，所以必须抛（N-220 ②，与「每处 update 查行数」惯例对齐）。
        if (sequenceMapper.updateSequenceValue(sequence.getId(), nextValue) != 1)
        {
            throw new ServiceException(String.format("编码规则【%s】周期【%s】的流水回写失败，未推进到 %d",
                    rule.getRuleCode(), periodKey, nextValue));
        }

        // §6.4 第 5 步：前缀 + 日期段 + 固定位数流水
        return buildCode(rule, datePart, serial);
    }

    @Override
    public String currentPrefix(String ruleCode)
    {
        CodeRule rule = loadEnabledRule(ruleCode);
        String resetType = normalizeResetType(rule);
        LocalDate businessDay = businessDate(rule);
        String periodKey = resolvePeriodKey(rule, resetType, businessDay);
        String datePart = resolveDatePart(rule, resetType, periodKey, businessDay);
        return buildCode(rule, datePart, StringUtils.EMPTY);
    }

    /**
     * 取号守卫（N-215）：只抬下界，不占号。
     * <p>
     * 与 {@link #generate(String)} 一样用 REQUIRES_NEW，理由更硬：generate 的流水行锁在独立连接里，
     * 本方法若留在调用方事务内，锁会一直握到业务事务结束，随后 generate 拿同一行就会等自己外层释放——
     * 跨连接自锁，表现是偶发锁超时而不是明确的错。
     */
    @Override
    @Transactional(rollbackFor = Exception.class, propagation = Propagation.REQUIRES_NEW)
    public void ensureMinimum(String ruleCode, long minimumValue)
    {
        if (minimumValue < 1)
        {
            return;
        }
        CodeRule rule = loadEnabledRule(ruleCode);
        String resetType = normalizeResetType(rule);
        String periodKey = resolvePeriodKey(rule, resetType, businessDate(rule));
        sequenceMapper.raiseSequenceToAtLeast(IdWorker.getId(), rule.getRuleCode(), periodKey, minimumValue);
    }

    /**
     * 发号五步之一：只认启用中的规则。查不到（规则没配 or status = '1'）都不发号，
     * 这是文档 §6.6 点名要补的「规则停用检查」——停用规则继续出号，等于让业务方拿着
     * 一个已下架的前缀去打印单据。
     */
    private CodeRule loadEnabledRule(String ruleCode)
    {
        if (StringUtils.isBlank(ruleCode))
        {
            throw new ServiceException("编码规则标识不能为空");
        }
        CodeRule rule = baseMapper.selectEnabledByRuleCode(ruleCode.trim());
        if (StringUtils.isNull(rule))
        {
            throw new ServiceException(String.format("编码规则【%s】不存在或已停用", ruleCode));
        }
        return rule;
    }

    /**
     * 脏的 reset_type 不能当成 NEVER 放过：那会让所有单据挤到同一行流水上，
     * 位数用满之后才在业务表的唯一索引上炸，排查成本比现在抛要高得多。
     */
    private String normalizeResetType(CodeRule rule)
    {
        String resetType = StringUtils.upperCase(StringUtils.trimToEmpty(rule.getResetType()));
        if (RESET_NEVER.equals(resetType) || RESET_YEAR.equals(resetType)
                || RESET_MONTH.equals(resetType) || RESET_DAY.equals(resetType))
        {
            return resetType;
        }
        throw new ServiceException(String.format("编码规则【%s】的重置周期【%s】非法，仅支持 NEVER/YEAR/MONTH/DAY",
                rule.getRuleCode(), rule.getResetType()));
    }

    /**
     * 发号五步之二：按 reset_type 算周期键（锁行粒度）。
     * 周期键只由重置周期推导，不看 date_format——date_format 只管编码上打印的那一段，
     * 两者混用会让「按月重置」和「按天展示」对不上同一行流水。
     */
    private String resolvePeriodKey(CodeRule rule, String resetType, LocalDate businessDay)
    {
        if (RESET_NEVER.equals(resetType))
        {
            return PERIOD_ALL;
        }
        return formatBusinessDate(rule, businessDay, periodPatternOf(resetType));
    }

    /**
     * 编码上打印的日期段（第五步格式化的前半）。
     * 日期段粒度粗于重置周期时必须拦下来（例如按月重置却只打 yyyy），否则新周期会从 00001
     * 重发一遍同样的字符串，业务表的编码唯一索引直到 INSERT 才报错——那是最难定位的一类重号。
     * date_format 留空时退回周期键；NEVER 且留空则不带日期段。
     */
    private String resolveDatePart(CodeRule rule, String resetType, String periodKey, LocalDate businessDay)
    {
        String pattern = StringUtils.trimToEmpty(rule.getDateFormat());
        if (StringUtils.isEmpty(pattern))
        {
            return PERIOD_ALL.equals(periodKey) ? StringUtils.EMPTY : periodKey;
        }
        String requiredPart = datePartOf(resetType);
        if (StringUtils.isNotEmpty(requiredPart) && !pattern.contains(requiredPart))
        {
            throw new ServiceException(String.format(
                    "编码规则【%s】的日期格式【%s】粒度粗于重置周期【%s】，跨周期会重号",
                    rule.getRuleCode(), pattern, resetType));
        }
        return formatBusinessDate(rule, businessDay, pattern);
    }

    /** 流水位数补零（第五步格式化的后半）；位数用满说明当期号段到头，必须停下来人工扩位，不能静默进位 */
    private String formatSerial(CodeRule rule, long nextValue, int sequenceLength)
    {
        String serial = StringUtils.leftPad(String.valueOf(nextValue), sequenceLength, '0');
        if (serial.length() > sequenceLength)
        {
            throw new ServiceException(String.format("编码规则【%s】在当前周期内的流水号已用满 %d 位",
                    rule.getRuleCode(), sequenceLength));
        }
        return serial;
    }

    /** 发号五步之五：拼号 = 前缀 + 日期段 + 固定位数流水；日期段为空时前缀与流水直连（如 B0001），不留分隔符 */
    private String buildCode(CodeRule rule, String datePart, String serial)
    {
        StringBuilder code = new StringBuilder(StringUtils.trimToEmpty(rule.getPrefix()));
        if (StringUtils.isNotEmpty(datePart))
        {
            code.append(SEPARATOR).append(datePart).append(SEPARATOR);
        }
        return code.append(serial).toString();
    }

    private int requireSequenceLength(CodeRule rule)
    {
        Integer sequenceLength = rule.getSequenceLength();
        if (sequenceLength == null || sequenceLength.intValue() < 1 || sequenceLength.intValue() > MAX_SEQUENCE_LENGTH)
        {
            throw new ServiceException(String.format("编码规则【%s】的流水位数【%s】非法，允许 1~%d",
                    rule.getRuleCode(), sequenceLength, MAX_SEQUENCE_LENGTH));
        }
        return sequenceLength.intValue();
    }

    private String periodPatternOf(String resetType)
    {
        if (RESET_YEAR.equals(resetType))
        {
            return PATTERN_YEAR;
        }
        if (RESET_MONTH.equals(resetType))
        {
            return PATTERN_MONTH;
        }
        return PATTERN_DAY;
    }

    /** 该重置周期下，编码日期段至少要包含的格式位；NEVER 不约束 */
    private String datePartOf(String resetType)
    {
        if (RESET_YEAR.equals(resetType))
        {
            return "yy";
        }
        if (RESET_MONTH.equals(resetType))
        {
            return "MM";
        }
        if (RESET_DAY.equals(resetType))
        {
            return "dd";
        }
        return StringUtils.EMPTY;
    }

    private LocalDate businessDate(CodeRule rule)
    {
        try
        {
            return LocalDate.now(ZoneId.of(businessTimeZone));
        }
        catch (DateTimeException e)
        {
            throw new ServiceException(String.format("编码规则【%s】的业务时区【%s】非法",
                    rule.getRuleCode(), businessTimeZone));
        }
    }

    private String formatBusinessDate(CodeRule rule, LocalDate businessDay, String pattern)
    {
        try
        {
            return businessDay.format(DateTimeFormatter.ofPattern(pattern));
        }
        catch (IllegalArgumentException | DateTimeException e)
        {
            throw new ServiceException(String.format("编码规则【%s】的日期格式【%s】无法解析",
                    rule.getRuleCode(), pattern));
        }
    }
}
