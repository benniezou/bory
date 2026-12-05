package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.system.number.domain.SysNumberLog;
import com.bory.system.number.domain.SysNumberSequence;
import com.bory.system.number.engine.NumberRuleResolver;
import com.bory.system.number.engine.ResolvedNumberRule;
import com.bory.system.number.mapper.SysNumberLogMapper;
import com.bory.system.number.mapper.SysNumberSequenceMapper;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产编号 ASSET_INFO 走统一编码引擎的规则验证。
 * <p>
 * 规则 v2 分段为「分类代码-年月-3位流水」，无条件下发号；
 * 预览不消耗流水，正式发号会写流水行与生成日志。
 * <p>
 * 本类带 {@link Transactional}，测试结束整体回滚：不消耗真实流水、不遗留发号日志。
 * </p>
 * 手工运行：<pre>mvn test -pl bory-admin -Dtest=AssetInfoNumberRuleIT</pre>
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
@Transactional
class AssetInfoNumberRuleIT
{
    private static final String BUSINESS_TYPE = "ASSET_INFO";

    private static final String CATEGORY_CODE = "C01010301";

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private NumberRuleResolver ruleResolver;

    @Autowired
    private SysNumberLogMapper numberLogMapper;

    @Autowired
    private SysNumberSequenceMapper sequenceMapper;

    @Test
    void assetInfoRule_shouldRenderCategoryDateSequence()
    {
        Map<String, Object> context = new HashMap<>();
        context.put("categoryCode", CATEGORY_CODE);

        // 规则匹配：条件配置清空后，任何真实分类编码都应命中 v2（原条件 categoryCode=asset_code 会拒绝所有分类）
        ResolvedNumberRule resolved = ruleResolver.resolve(BUSINESS_TYPE, context);
        assertEquals("ASSET_INFO", resolved.getRule().getRuleCode());
        assertEquals(2, resolved.getRule().getVersion().intValue());
        assertEquals(5, resolved.getSegments().size(), "规则应为 分类-分隔符-日期-分隔符-流水 五段");

        // 预览：不消耗流水，格式须为 分类-年月-三位流水
        String preview = businessNumberService.preview("ASSET_INFO", context);
        assertTrue(preview.matches("^C01010301-\\d{6}-\\d{3}$"), "预览编码格式不符：" + preview);

        // 正式发号：消耗流水并写生成日志
        String code = businessNumberService.generate(BUSINESS_TYPE, context);
        assertTrue(code.matches("^C01010301-\\d{6}-\\d{3}$"), "正式编码格式不符：" + code);

        SysNumberLog numberLog = numberLogMapper.selectOne(new LambdaQueryWrapper<SysNumberLog>()
                .eq(SysNumberLog::getBusinessCode, code)
                .last("LIMIT 1"));
        assertNotNull(numberLog, "发号日志应落库");
        assertEquals("ASSET_INFO", numberLog.getRuleCode());
        assertEquals(2, numberLog.getRuleVersion().intValue());
        assertTrue(numberLog.getContextSnapshot().contains(CATEGORY_CODE), "上下文快照应记录分类代码");

        SysNumberSequence sequence = sequenceMapper.selectOne(new LambdaQueryWrapper<SysNumberSequence>()
                .eq(SysNumberSequence::getRuleId, resolved.getRule().getId())
                .last("LIMIT 1"));
        assertNotNull(sequence, "流水行应存在");
        assertTrue(sequence.getCurrentValue() >= 1L, "流水值应已递增");
    }
}
