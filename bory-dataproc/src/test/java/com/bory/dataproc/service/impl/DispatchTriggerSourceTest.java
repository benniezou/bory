package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.Method;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.domain.DispatchLog;

/**
 * Q073/BORY-12-0148 失败补偿可观测面：运行日志 trigger_source 需能区分
 * 常规手工执行(MANUAL)、定时任务(JOB)与失败批次重跑(REPLAY)，
 * 否则补偿动作与日常执行在 dat_run_log 里不可分辨，同步失败无法审计。
 */
class DispatchTriggerSourceTest
{
    @Test
    @DisplayName("无登录态且无覆盖来源 → JOB（Quartz 线程口径不变）")
    void jobWhenNoOperatorNoOverride()
    {
        assertEquals(DispatchLog.TRIGGER_JOB, DispatchInfoServiceImpl.resolveTriggerSource(null, null));
    }

    @Test
    @DisplayName("有登录态且无覆盖来源 → MANUAL（原口径逐字不变）")
    void manualWhenOperatorNoOverride()
    {
        assertEquals(DispatchLog.TRIGGER_MANUAL, DispatchInfoServiceImpl.resolveTriggerSource("bennie", null));
        assertEquals(DispatchLog.TRIGGER_MANUAL, DispatchInfoServiceImpl.resolveTriggerSource("bennie", "  "));
    }

    @Test
    @DisplayName("失败批次重跑覆盖为 REPLAY，即使无登录态（补偿来源优先于线程推断）")
    void replayOverrideWins()
    {
        assertEquals(DispatchLog.TRIGGER_REPLAY, DispatchInfoServiceImpl.resolveTriggerSource("bennie", DispatchLog.TRIGGER_REPLAY));
        assertEquals(DispatchLog.TRIGGER_REPLAY, DispatchInfoServiceImpl.resolveTriggerSource(null, DispatchLog.TRIGGER_REPLAY));
    }

    @Test
    @DisplayName("API 覆盖放行；未知/伪造值回落原推断，防借重跑通道伪造审计")
    void apiAllowedAndUnknownFallsBack()
    {
        assertEquals(DispatchLog.TRIGGER_API, DispatchInfoServiceImpl.resolveTriggerSource(null, DispatchLog.TRIGGER_API));
        assertEquals(DispatchLog.TRIGGER_MANUAL, DispatchInfoServiceImpl.resolveTriggerSource("bennie", "HACK"));
        // 常量声明的小写形态不在白名单内（大小写敏感），必须回落
        assertEquals(DispatchLog.TRIGGER_JOB, DispatchInfoServiceImpl.resolveTriggerSource(null, "replay"));
    }

    @Test
    @DisplayName("常量取值与 DispatchLog.triggerSource 字段注释口径一致")
    void constantsMatchContract()
    {
        assertEquals("MANUAL", DispatchLog.TRIGGER_MANUAL);
        assertEquals("JOB", DispatchLog.TRIGGER_JOB);
        assertEquals("API", DispatchLog.TRIGGER_API);
        assertEquals("REPLAY", DispatchLog.TRIGGER_REPLAY);
    }

    @Test
    @DisplayName("接口新增带触发来源的执行入口，重跑端点必须走它")
    void interfaceExposesTriggerAwareExecute() throws Exception
    {
        Method m = com.bory.dataproc.service.IDispatchInfoService.class
                .getMethod("executeFieldMapping", Long.class, String.class);
        assertNotNull(m);
        assertEquals(com.bory.dataproc.domain.dto.TransformResult.class, m.getReturnType());
    }
}
