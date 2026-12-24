package com.bory.web.controller.monitor.ops;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.qms.outbox.service.IQualityOutboxService;

/**
 * QMS 集成发件箱运维出口（N-182 剩余项）：死信列表 + 人工重投。
 *
 * <p>{@link OutboxMetricsController} 只给量（含 dead 计数），本类给「是哪几条」以及把行放回队列的手段。
 * 没有这两个出口时，DEAD 事件只能靠人工改库恢复，而改库既无留痕也无校验。</p>
 *
 * <p>列表复用只读权限点 {@code monitor:server:list}，与指标同口径，不新增菜单数据；重投是写操作，
 * 单独一个 {@code monitor:outbox:replay}，可以只授予运维角色。重投留痕走 {@code sys_oper_log}
 * （{@code qm_integration_outbox} 没有操作人列，补列属 DDL 变更需另行授权）。</p>
 *
 * <p>重投不重复搬运库存：消费者每步都先查幂等流水（{@code countAppliedTransition}），
 * 已生效的事件重放只会被守卫挡下。</p>
 *
 * @author bory
 * @date 2026-12-24
 */
@RestController
@RequestMapping("/monitor/outbox")
public class OutboxOpsController extends BaseController
{
    @Autowired
    private IQualityOutboxService qualityOutboxService;

    @PreAuthorize("@ss.hasPermi('monitor:server:list')")
    @GetMapping("/dead")
    public AjaxResult dead(@RequestParam(required = false) Integer limit)
    {
        return AjaxResult.success(qualityOutboxService.selectDeadLetters(limit));
    }

    /** 人工重投：只有 DEAD 能放回队列，0 行表示状态不允许 */
    @PreAuthorize("@ss.hasPermi('monitor:outbox:replay')")
    @Log(title = "QMS集成发件箱", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/replay")
    public AjaxResult replay(@PathVariable Long id)
    {
        if (qualityOutboxService.requeueForReplay(id) == 0)
        {
            throw new ServiceException("该事件不是可重投的死信（仅 target_system=ERP 且 publish_status=DEAD 可重投），"
                    + "或已被重投，请刷新死信列表确认");
        }
        return success("已重新入队，等待消费轮次取用");
    }
}
