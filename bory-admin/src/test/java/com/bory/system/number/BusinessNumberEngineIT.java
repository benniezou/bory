package com.bory.system.number;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.constant.Constants;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.system.number.domain.SysNumberLog;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.domain.SysNumberSequence;
import com.bory.system.number.dto.NumberRuleDesign;
import com.bory.system.number.mapper.SysNumberLogMapper;
import com.bory.system.number.mapper.SysNumberRuleMapper;
import com.bory.system.number.mapper.SysNumberRuleSegmentMapper;
import com.bory.system.number.mapper.SysNumberSequenceMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.number.service.ISysNumberRuleService;

/**
 * 统一业务编码引擎集成测试
 * <p>
 * 覆盖设计验收清单中的关键项：生成格式 / 预览不消耗 / 条件匹配 / 并发唯一 / 事务回滚。
 * 命名以 IT 结尾，默认 `mvn test` 不执行（避免 CI 依赖库表），手工运行：
 * <pre>mvn test -pl bory-admin -Dtest=BusinessNumberEngineIT</pre>
 * 依赖：MySQL（aerps）已执行 sql/number_engine 下 01~03 脚本；Redis 可用。
 *
 * @author bory
 */
@SpringBootTest
class BusinessNumberEngineIT
{
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private ISysNumberRuleService numberRuleService;

    @Autowired
    private SysNumberRuleMapper ruleMapper;

    @Autowired
    private SysNumberRuleSegmentMapper segmentMapper;

    @Autowired
    private SysNumberSequenceMapper sequenceMapper;

    @Autowired
    private SysNumberLogMapper logMapper;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    /**
     * 迁移规则生成：编码格式必须与旧引擎一致（PO-yyyyMM-00001），流水递增并写日志。
     * 方法级事务在测试结束后回滚，不污染开发库。
     */
    @Test
    @Transactional
    void generate_migratedRule_shouldKeepOldFormatAndConsumeSequence()
    {
        SysNumberRule rule = requireMigratedRule("PURCHASE_ORDER");
        String periodKey = LocalDate.now(ZONE).format(DateTimeFormatter.ofPattern("yyyyMM"));
        long base = currentValueOr(rule, "GLOBAL", periodKey, rule.getSequenceStart() - 1);

        Map<String, Object> context = new HashMap<>();
        context.put("purchaseType", "RAW");
        String first = businessNumberService.generate("PURCHASE_ORDER", context);
        String second = businessNumberService.generate("PURCHASE_ORDER", context);

        String expectedPrefix = "PO-" + periodKey + "-";
        assertEquals(expectedPrefix + pad(base + 1, rule.getSequenceLength()), first);
        assertEquals(expectedPrefix + pad(base + 2, rule.getSequenceLength()), second);

        SysNumberSequence after = sequenceMapper.selectByKey(rule.getId(), "GLOBAL", periodKey);
        assertNotNull(after);
        assertEquals(base + 2, after.getCurrentValue().longValue(), "两次生成后流水应递增 2");

        Long logs = logMapper.selectCount(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getRuleId, rule.getId())
                .in(SysNumberLog::getBusinessCode, first, second));
        assertEquals(2L, logs, "每次正式生成都应写一条编码生成日志");
    }

    /**
     * 预览：多次预览结果一致、不消耗正式流水号、不写日志
     */
    @Test
    @Transactional
    void preview_shouldNotConsumeSequenceAndStayStable()
    {
        SysNumberRule rule = requireMigratedRule("PURCHASE_ORDER");
        String periodKey = LocalDate.now(ZONE).format(DateTimeFormatter.ofPattern("yyyyMM"));
        long base = currentValueOr(rule, "GLOBAL", periodKey, rule.getSequenceStart() - 1);

        Map<String, Object> context = new HashMap<>();
        context.put("purchaseType", "RAW");
        String p1 = businessNumberService.preview("PURCHASE_ORDER", context);
        String p2 = businessNumberService.preview("PURCHASE_ORDER", context);

        assertEquals(p1, p2, "连续预览应返回同一个模拟结果");
        assertEquals("PO-" + periodKey + "-" + pad(base + 1, rule.getSequenceLength()), p1);

        long afterValue = currentValueOr(rule, "GLOBAL", periodKey, base);
        assertEquals(base, afterValue, "预览不得消耗正式流水号");

        Long logs = logMapper.selectCount(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getRuleId, rule.getId()));
        assertEquals(0L, logs, "预览不得写生成日志");
    }

    /**
     * 条件匹配：同业务类型下按上下文命中不同规则；无条件规则作为默认回落。
     * 两条测试规则各自持有独立流水（rule_id 隔离）。
     */
    @Test
    @Transactional
    void generate_shouldMatchRuleByConditionAndFallback()
    {
        String suffix = String.valueOf(System.nanoTime());
        String businessType = "IT_COND_" + suffix;
        String conditional = "IT_COND_RAW_" + suffix;
        String fallback = "IT_COND_DEF_" + suffix;

        SysNumberRule rawRule = newRule(conditional, businessType,
                "{\"operator\":\"AND\",\"conditions\":[{\"field\":\"purchaseType\",\"operator\":\"EQ\",\"value\":\"RAW\"}]}", 10);
        ruleMapper.insert(rawRule);
        insertSimpleSegments(rawRule.getId(), "TST");

        SysNumberRule defRule = newRule(fallback, businessType, null, 100);
        ruleMapper.insert(defRule);
        insertSimpleSegments(defRule.getId(), "DEF");

        Map<String, Object> rawCtx = new HashMap<>();
        rawCtx.put("purchaseType", "RAW");
        assertEquals("TST-0001", businessNumberService.generate(businessType, rawCtx));

        // 非 RAW 上下文：条件不命中，回落到优先级 100 的无条件规则
        Map<String, Object> eqpCtx = new HashMap<>();
        eqpCtx.put("purchaseType", "EQP");
        assertEquals("DEF-0001", businessNumberService.generate(businessType, eqpCtx));

        assertEquals(1L, logMapper.selectCount(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getRuleId, rawRule.getId())));
        assertEquals(1L, logMapper.selectCount(Wrappers.<SysNumberLog>lambdaQuery()
                .eq(SysNumberLog::getRuleId, defRule.getId())));
    }

    /**
     * 并发唯一性：多线程同时取号，不得出现重复编码，流水恰好走到线程数。
     * 该用例需要真实提交（并发线程各自独立事务），因此不加 @Transactional，
     * 使用独立测试规则并在 finally 中清理，避免影响迁移数据。
     */
    @Test
    void concurrentGenerate_shouldNotProduceDuplicates() throws Exception
    {
        String suffix = String.valueOf(System.nanoTime());
        String businessType = "IT_CC_" + suffix;
        SysNumberRule rule = newRule("IT_CC_RULE_" + suffix, businessType, null, 100);
        ruleMapper.insert(rule);
        insertSimpleSegments(rule.getId(), "CC");

        int threads = 48;
        Set<String> codes = ConcurrentHashMap.newKeySet();
        AtomicInteger errors = new AtomicInteger();
        Set<String> errorSamples = ConcurrentHashMap.newKeySet();
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try
        {
            for (int i = 0; i < threads; i++)
            {
                pool.submit(() -> {
                    ready.countDown();
                    try
                    {
                        start.await();
                        codes.add(businessNumberService.generate(businessType, new HashMap<>()));
                    }
                    catch (Exception e)
                    {
                        errors.incrementAndGet();
                        if (errorSamples.size() < 3)
                        {
                            errorSamples.add(e.getClass().getSimpleName() + ": " + e.getMessage());
                        }
                    }
                    finally
                    {
                        done.countDown();
                    }
                });
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "工作线程未就绪");
            start.countDown();
            assertTrue(done.await(120, TimeUnit.SECONDS), "并发取号超时");

            assertEquals(0, errors.get(), "并发取号不应出现异常: " + errorSamples);
            assertEquals(threads, codes.size(), "并发场景下编码必须唯一");

            SysNumberSequence seq = sequenceMapper.selectByKey(rule.getId(), "GLOBAL", "ALL");
            assertNotNull(seq);
            assertEquals(threads, seq.getCurrentValue().longValue(), "流水应恰好分配到线程数");
        }
        finally
        {
            pool.shutdownNow();
            logMapper.delete(Wrappers.<SysNumberLog>lambdaQuery().eq(SysNumberLog::getRuleId, rule.getId()));
            sequenceMapper.delete(Wrappers.<SysNumberSequence>lambdaQuery().eq(SysNumberSequence::getRuleId, rule.getId()));
            segmentMapper.delete(Wrappers.<SysNumberRuleSegment>lambdaQuery().eq(SysNumberRuleSegment::getRuleId, rule.getId()));
            ruleMapper.deleteById(rule.getId());
        }
    }

    /**
     * 事务回滚：业务保存失败时，流水分配必须随外层事务一起回滚（REQUIRED 语义）。
     */
    @Test
    void generateInsideBusinessTransaction_shouldRollbackSequenceOnFailure()
    {
        SysNumberRule rule = requireMigratedRule("PURCHASE_ORDER");
        String periodKey = LocalDate.now(ZONE).format(DateTimeFormatter.ofPattern("yyyyMM"));
        long base = currentValueOr(rule, "GLOBAL", periodKey, rule.getSequenceStart() - 1);

        TransactionTemplate template = new TransactionTemplate(transactionManager);
        Map<String, Object> context = new HashMap<>();
        context.put("purchaseType", "RAW");
        assertThrows(IllegalStateException.class, () -> template.execute(status -> {
            businessNumberService.generate("PURCHASE_ORDER", context);
            throw new IllegalStateException("模拟业务保存失败");
        }));

        assertEquals(base, currentValueOr(rule, "GLOBAL", periodKey, base),
                "外层事务回滚后流水必须回到原值");
    }

    /**
     * 管理员直接修订已启用规则：原版本原地生效（版本号/状态不变），下次取号即按新配置。
     */
    @Test
    @Transactional
    void saveDraft_publishedRule_byAdmin_shouldTakeEffectInPlace()
    {
        String suffix = String.valueOf(System.nanoTime());
        String businessType = "IT_ADM_" + suffix;
        SysNumberRule rule = newRule("IT_ADM_RULE_" + suffix, businessType, null, 100);
        ruleMapper.insert(rule);
        insertSimpleSegments(rule.getId(), "OLD");

        loginAs(Constants.ADMIN_USER_ID);

        NumberRuleDesign design = new NumberRuleDesign();
        design.setRule(ruleMapper.selectById(rule.getId()));
        List<SysNumberRuleSegment> segments = segmentMapper.selectByRuleId(rule.getId());
        for (SysNumberRuleSegment segment : segments)
        {
            if ("FIXED".equals(segment.getSegmentType()))
            {
                segment.setSegmentValue("NEW");
            }
        }
        design.setSegments(segments);

        assertEquals(1, numberRuleService.saveDraft(design));

        SysNumberRule after = ruleMapper.selectById(rule.getId());
        assertEquals(Integer.valueOf(1), after.getStatus(), "原地修订不得改变版本状态");
        assertEquals(Integer.valueOf(1), after.getVersion(), "原地修订不得改变版本号");
        assertEquals("NEW-0001", businessNumberService.generate(businessType, new HashMap<>()),
                "修订后应立即可按新配置发号");
    }

    /**
     * 非管理员修订已启用规则：必须拒绝，且提示仅管理员可改。
     */
    @Test
    @Transactional
    void saveDraft_publishedRule_byNonAdmin_shouldBeRejected()
    {
        String suffix = String.valueOf(System.nanoTime());
        String businessType = "IT_NONADM_" + suffix;
        SysNumberRule rule = newRule("IT_NONADM_RULE_" + suffix, businessType, null, 100);
        ruleMapper.insert(rule);
        insertSimpleSegments(rule.getId(), "OLD");

        loginAs(Constants.ADMIN_USER_ID + 1);

        NumberRuleDesign design = new NumberRuleDesign();
        design.setRule(ruleMapper.selectById(rule.getId()));
        design.setSegments(segmentMapper.selectByRuleId(rule.getId()));

        ServiceException error = assertThrows(ServiceException.class, () -> numberRuleService.saveDraft(design));
        assertTrue(error.getMessage().contains("仅管理员"),
                "非管理员修改已发布规则应被拒绝: " + error.getMessage());
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    /** 注入登录上下文：超级管理员走 userId 白名单，其余按普通用户（无 admin 角色） */
    private void loginAs(Long userId)
    {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setUserName("it-user-" + userId);
        user.setRoles(Collections.emptyList());
        LoginUser loginUser = new LoginUser(userId, Long.valueOf(100L), user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, Collections.emptySet()));
    }

    private SysNumberRule requireMigratedRule(String ruleCode)
    {
        SysNumberRule rule = ruleMapper.selectOne(Wrappers.<SysNumberRule>lambdaQuery()
                .eq(SysNumberRule::getRuleCode, ruleCode)
                .eq(SysNumberRule::getVersion, 1));
        assertNotNull(rule, "缺少迁移规则 " + ruleCode + " V1，请先执行 sql/number_engine/03_migrate_sys_code_rule.sql");
        return rule;
    }

    private long currentValueOr(SysNumberRule rule, String sequenceKey, String periodKey, long defaultValue)
    {
        SysNumberSequence seq = sequenceMapper.selectByKey(rule.getId(), sequenceKey, periodKey);
        return seq == null || seq.getCurrentValue() == null ? defaultValue : seq.getCurrentValue();
    }

    private SysNumberRule newRule(String ruleCode, String businessType, String conditionJson, int priority)
    {
        SysNumberRule rule = new SysNumberRule();
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleCode);
        rule.setBusinessType(businessType);
        rule.setVersion(1);
        rule.setPriority(priority);
        rule.setConditionConfig(conditionJson);
        rule.setResetType("NEVER");
        rule.setSequenceScope("GLOBAL");
        rule.setSequenceStart(1L);
        rule.setSequenceStep(1);
        rule.setSequenceLength(4);
        rule.setOverflowPolicy("ERROR");
        rule.setStatus(1);
        rule.setRemark("集成测试临时规则");
        rule.setDelFlag("0");
        return rule;
    }

    /** FIXED 前缀 + 分隔符 + 4 位流水（流水片段参数取自规则行） */
    private void insertSimpleSegments(Long ruleId, String prefix)
    {
        insertSegment(ruleId, "S1", "固定前缀", "FIXED", prefix, null, null, 1);
        insertSegment(ruleId, "S2", "分隔符", "SEPARATOR", "-", null, null, 2);
        insertSegment(ruleId, "S9", "流水号", "SEQUENCE", null, null, null, 3);
    }

    private void insertSegment(Long ruleId, String code, String name, String type,
            String value, String sourceField, String format, int order)
    {
        SysNumberRuleSegment segment = new SysNumberRuleSegment();
        segment.setRuleId(ruleId);
        segment.setSegmentCode(code);
        segment.setSegmentName(name);
        segment.setSegmentType(type);
        segment.setSegmentValue(value);
        segment.setSourceField(sourceField);
        segment.setFormatPattern(format);
        segment.setSegmentOrder(order);
        segment.setEnabled(1);
        segmentMapper.insert(segment);
    }

    private String pad(long value, int length)
    {
        return String.format("%0" + length + "d", value);
    }
}
