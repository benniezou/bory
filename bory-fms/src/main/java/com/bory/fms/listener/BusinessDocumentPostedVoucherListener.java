package com.bory.fms.listener;

import java.time.LocalDate;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.bory.common.event.BusinessDocumentPostedEvent;
import com.bory.fms.domain.FmGlVoucherTemplate;
import com.bory.fms.domain.dto.VoucherGenerateCommand;
import com.bory.fms.mapper.FmGlVoucherTemplateMapper;
import com.bory.fms.service.IFmVoucherGenerateService;

/**
 * 业务单据过账 → 自动凭证监听器。
 *
 * <p>库存等业务模块过账成功（实际写入流水）后，在<b>同一事务</b>内同步发布
 * {@link BusinessDocumentPostedEvent}，这里按 sourceSystem + sourceType 查启用模板：
 * 没有启用模板就<b>直接返回</b>——模板未配置即零行为变化，既不生成凭证也不抛错不告警；
 * 有启用模板才调用 {@link IFmVoucherGenerateService#generate} 生成草稿凭证。</p>
 *
 * <p>这里<b>不捕获异常</b>：一旦配置了模板，凭证生成失败（借贷不平、科目停用、期间未开等）
 * 必须让过账一起回滚，避免"库存已过账、账务却缺一张凭证"的静默不一致（审慎口径）。
 * 因此"启用模板存在性"同时是开关和风险承诺：先配好模板再启用，别在生产上拿它做灰度。</p>
 *
 * <p>幂等：上游只在 written &gt; 0 时发布事件，幂等重放不会重复投递；生成侧还有
 * sourceSystem:sourceType:sourceNo 唯一键二次兜底，且命中他人预植的来源键时报「来源键冲突」
 * 而非静默复用（BORY-12-0338），因此本监听器无需消费 generate 的返回值也不会漏建凭证；
 * 冲销事件的 sourceType 带 {@code :REVERSE} 后缀，与原始凭证的来源键天然不同。</p>
 *
 * @author bory
 * @date 2026-12-11
 */
@Component
public class BusinessDocumentPostedVoucherListener
{
    /** 模板启用标志：与 fm_gl_voucher_template.enabled 取值一致 */
    private static final Integer TEMPLATE_ENABLED = 1;

    private final FmGlVoucherTemplateMapper templateMapper;

    private final IFmVoucherGenerateService voucherGenerateService;

    public BusinessDocumentPostedVoucherListener(FmGlVoucherTemplateMapper templateMapper,
            IFmVoucherGenerateService voucherGenerateService)
    {
        this.templateMapper = templateMapper;
        this.voucherGenerateService = voucherGenerateService;
    }

    @EventListener
    public void onBusinessDocumentPosted(BusinessDocumentPostedEvent event)
    {
        if (event == null || event.getSourceSystem() == null || event.getSourceType() == null)
        {
            return;
        }
        // 开关：没有启用模板就什么都不做（绝大多数来源一开始都没有模板，属于正常配置态，不是异常）
        Long templateCount = templateMapper.selectCount(new LambdaQueryWrapper<FmGlVoucherTemplate>()
                .eq(FmGlVoucherTemplate::getSourceSystem, event.getSourceSystem())
                .eq(FmGlVoucherTemplate::getSourceType, event.getSourceType())
                .eq(FmGlVoucherTemplate::getEnabled, TEMPLATE_ENABLED));
        if (templateCount == null || templateCount == 0L)
        {
            return;
        }
        voucherGenerateService.generate(toCommand(event));
    }

    /**
     * 事件 → 生成命令：business 日期为空时回落当天；periodId 不传，由 generate 按日期定位期间。
     */
    private VoucherGenerateCommand toCommand(BusinessDocumentPostedEvent event)
    {
        VoucherGenerateCommand command = new VoucherGenerateCommand();
        command.setSourceSystem(event.getSourceSystem());
        command.setSourceType(event.getSourceType());
        command.setSourceId(event.getSourceId());
        command.setSourceNo(event.getSourceNo());
        command.setVoucherDate(event.getBizDate() == null ? LocalDate.now() : event.getBizDate());
        command.setPeriodId(null);
        command.setSummary(event.getSummary());
        command.setOperator(event.getOperator());
        command.setVariables(event.getVariables());
        return command;
    }
}
