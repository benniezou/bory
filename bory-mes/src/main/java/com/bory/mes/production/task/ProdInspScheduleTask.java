package com.bory.mes.production.task;

import java.util.Map;

import com.bory.mes.production.service.IProdInspScheduleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 生产巡检自动排程定时任务
 * <p>
 * 由 sys_job（invoke_target = prodInspScheduleTask.schedule()）每分钟触发：
 * 为已启用计划补齐未来 24 小时任务，并刷新逾期标记。
 * Bean 放在 bory-production，Quartz 侧只按 bean 名反射调用，不引入编译依赖。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Component("prodInspScheduleTask")
public class ProdInspScheduleTask
{
    private static final Logger log = LoggerFactory.getLogger(ProdInspScheduleTask.class);

    @Autowired
    private IProdInspScheduleService scheduleService;

    /**
     * 排程入口：异常必须吞掉并记录，避免一次失败让 Quartz 把任务置为 ERROR 后不再触发
     */
    public void schedule()
    {
        try
        {
            Map<String, Object> stats = scheduleService.scheduleOnce();
            log.debug("生产巡检排程统计: {}", stats);
        }
        catch (Exception e)
        {
            log.error("生产巡检自动排程执行失败", e);
        }
    }
}
