package com.bory.eam.mold.listener;

import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.bory.common.event.ProductionOrderStatusEvent;
import com.bory.eam.mold.domain.MoldUsage;
import com.bory.eam.mold.domain.dto.FinishUsageDTO;
import com.bory.eam.mold.service.IMoldUsageService;

/**
 * 生产工单终态 → 模具自动下模监听器（EAM-00-B B3：寿命累计 MES 事件流入、EAM 单写）。
 * <p>
 * 工单到 COMPLETED/CLOSED/CANCELLED 后，其上未下模的 PRODUCTION 使用记录逐条走
 * {@link IMoldUsageService#finishUsage} 结算（OUTPUT_QTY 取系统基线差自动值），
 * 消除"工单已终、模具永久 IN_USE 占用"的悬挂态。COUNTER 计量拿不到结束计数器读数，
 * 不自动结算，只 WARN 留痕由车间补录。
 * </p>
 * <p>
 * 与 PMC {@code ProductionOrderTaskStatusListener} 同口径：同事务同步消费，结算异常照抛
 * 联动回滚（{@code uk_life_idem} 与 finishUsage 幂等分支保证重放安全）；寿命/台账写入
 * 单点仍全部收敛在 EAM 的 {@code finishUsage}，MES 不碰。
 * </p>
 *
 * @author bory
 * @date 2026-12-25
 */
@Component
public class MoldUsageOrderFinalizeListener
{
    private static final Logger log = LoggerFactory.getLogger(MoldUsageOrderFinalizeListener.class);

    /** 触发自动下模的工单终态（字典 erp_mo_status）；PARTIAL_COMPLETED 仍可能续报工，不触发 */
    private static final Set<String> FINAL_MO_STATUSES = Set.of("COMPLETED", "CLOSED", "CANCELLED");

    /** 模次计量：下模必须人工录入结束读数（design §5.2），自动结算会拿假读数扣寿命 */
    private static final String LIFE_COUNTER = "COUNTER";

    /** 事件缺操作人时的台账/状态日志署名 */
    private static final String OPERATOR_SYSTEM = "system";

    @Autowired
    private IMoldUsageService moldUsageService;

    @EventListener
    public void onMoStatusChanged(ProductionOrderStatusEvent event)
    {
        if (event == null || event.getProductionOrderId() == null
                || !FINAL_MO_STATUSES.contains(event.getToMoStatus()))
        {
            return;
        }
        List<MoldUsage> openUsages = moldUsageService.selectOpenProductionsByOrder(event.getProductionOrderId());
        if (openUsages == null || openUsages.isEmpty())
        {
            return;
        }
        String operator = StringUtils.hasText(event.getOperator()) ? event.getOperator() : OPERATOR_SYSTEM;
        for (MoldUsage usage : openUsages)
        {
            if (LIFE_COUNTER.equals(usage.getLifeMethod()))
            {
                log.warn("工单终态自动下模跳过（模次计量需人工录入结束读数，模具保持占用待补录）："
                        + "usageNo={}, moNo={}, moldId={}", usage.getUsageNo(), event.getMoNo(), usage.getMoldId());
                continue;
            }
            FinishUsageDTO dto = new FinishUsageDTO();
            dto.setUsageId(usage.getId());
            moldUsageService.finishUsage(dto, operator);
            log.info("工单终态自动下模结算完成: usageNo={}, moNo={}, toMoStatus={}",
                    usage.getUsageNo(), event.getMoNo(), event.getToMoStatus());
        }
    }
}
