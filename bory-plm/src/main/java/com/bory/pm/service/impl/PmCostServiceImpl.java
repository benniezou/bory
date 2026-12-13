package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.service.IExchangeRateService;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProject;
import com.bory.pm.domain.PmProjectCostRecord;
import com.bory.pm.domain.vo.PmBudgetUsageVO;
import com.bory.pm.mapper.PmProjectCostRecordMapper;
import com.bory.pm.service.IPmCostService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * 项目成本服务实现
 * <p>
 * 成本只允许挂在可编辑项目上；本位币金额与汇率一律在落库时冻结快照（fx_rate / fx_rate_date /
 * fx_source / fx_archive_id / fx_rate_type），后续汇率变动不会回改历史成本。
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmCostServiceImpl implements IPmCostService
{
    /** 本位币成本无需查汇率档案，来源标记 */
    private static final String FX_SOURCE_BASE = "BASE";
    /** 汇率类型缺省值（md_exchange_rate.rate_type：DAILY / PERIOD_END / MONTH_AVG） */
    private static final String DEFAULT_RATE_TYPE = "DAILY";
    /** V1 仅支持手工录入 */
    private static final String COST_SOURCE_MANUAL = "MANUAL";
    private static final String DEFAULT_CURRENCY = "CNY";
    private static final int BASE_AMOUNT_SCALE = 4;

    private final PmProjectCostRecordMapper costRecordMapper;
    private final IPmProjectService projectService;
    private final IExchangeRateService exchangeRateService;
    private final BusinessNumberService businessNumberService;
    private final PmBudgetUsageSupport budgetUsageSupport;

    public PmCostServiceImpl(PmProjectCostRecordMapper costRecordMapper,
                             IPmProjectService projectService,
                             IExchangeRateService exchangeRateService,
                             BusinessNumberService businessNumberService,
                             PmBudgetUsageSupport budgetUsageSupport)
    {
        this.costRecordMapper = costRecordMapper;
        this.projectService = projectService;
        this.exchangeRateService = exchangeRateService;
        this.businessNumberService = businessNumberService;
        this.budgetUsageSupport = budgetUsageSupport;
    }

    @Override
    public IPage<PmProjectCostRecord> pageCosts(Page<PmProjectCostRecord> page, PmProjectCostRecord query,
                                                String beginDate, String endDate)
    {
        LambdaQueryWrapper<PmProjectCostRecord> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectCostRecord::getProjectId, query.getProjectId())
                    .like(StringUtils.hasText(query.getCostNo()), PmProjectCostRecord::getCostNo, query.getCostNo())
                    .eq(StringUtils.hasText(query.getCostCategory()),
                            PmProjectCostRecord::getCostCategory, query.getCostCategory())
                    .eq(StringUtils.hasText(query.getCostSourceType()),
                            PmProjectCostRecord::getCostSourceType, query.getCostSourceType())
                    .eq(StringUtils.hasText(query.getCurrency()),
                            PmProjectCostRecord::getCurrency, query.getCurrency())
                    .eq(StringUtils.hasText(query.getApprovalStatus()),
                            PmProjectCostRecord::getApprovalStatus, query.getApprovalStatus());
        }
        if (StringUtils.hasText(beginDate))
        {
            wrapper.ge(PmProjectCostRecord::getCostDate, parseDate(beginDate, "开始日期"));
        }
        if (StringUtils.hasText(endDate))
        {
            wrapper.le(PmProjectCostRecord::getCostDate, parseDate(endDate, "结束日期"));
        }
        if (query != null && query.getProjectId() != null)
        {
            projectService.requireProjectReadAccess(query.getProjectId());
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmProjectCostRecord::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectCostRecord::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectCostRecord::getCostDate)
                .orderByDesc(PmProjectCostRecord::getGmtCreate);
        return costRecordMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectCostRecord getCostById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("成本记录ID不能为空");
        }
        PmProjectCostRecord cost = costRecordMapper.selectById(id);
        if (cost == null)
        {
            throw new ServiceException("成本记录不存在或已删除");
        }
        projectService.requireProjectReadAccess(cost.getProjectId());
        return cost;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCost(PmProjectCostRecord cost)
    {
        if (cost == null || cost.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        PmProject project = projectService.requireEditableProject(cost.getProjectId());
        if (StringUtils.hasText(cost.getCostSourceType())
                && !COST_SOURCE_MANUAL.equals(cost.getCostSourceType()))
        {
            throw new ServiceException("V1 仅支持手工录入成本（MANUAL）");
        }
        cost.setCostSourceType(COST_SOURCE_MANUAL);
        if (!StringUtils.hasText(cost.getCurrency()))
        {
            cost.setCurrency(baseCurrencyOf(project));
        }
        validateCost(cost);
        applyFxSnapshot(cost, project);
        cost.setId(null);
        cost.setCostNo(businessNumberService.generate(PmConstants.NUMBER_COST, Map.of()));
        cost.setApprovalStatus(PmConstants.COST_DRAFT);
        cost.setSubmittedBy(SecurityUtils.getUserId());
        cost.setApprovedBy(null);
        cost.setApprovedAt(null);
        costRecordMapper.insert(cost);
        return cost.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCost(PmProjectCostRecord cost)
    {
        if (cost == null || cost.getId() == null)
        {
            throw new ServiceException("成本记录ID不能为空");
        }
        OptimisticLockUtils.requireVersion(cost.getVersion(), "成本记录");
        PmProjectCostRecord existing = getCostById(cost.getId());
        PmProject project = projectService.requireEditableProject(existing.getProjectId());
        if (!PmConstants.COST_DRAFT.equals(existing.getApprovalStatus()))
        {
            throw new ServiceException("仅草稿状态的成本可以修改");
        }
        boolean fxAffected = false;
        if (cost.getCostDate() != null && !cost.getCostDate().equals(existing.getCostDate()))
        {
            existing.setCostDate(cost.getCostDate());
            fxAffected = true;
        }
        if (cost.getAmount() != null
                && (existing.getAmount() == null || cost.getAmount().compareTo(existing.getAmount()) != 0))
        {
            existing.setAmount(cost.getAmount());
            fxAffected = true;
        }
        if (StringUtils.hasText(cost.getCurrency())
                && !cost.getCurrency().equalsIgnoreCase(existing.getCurrency()))
        {
            existing.setCurrency(cost.getCurrency());
            fxAffected = true;
        }
        if (StringUtils.hasText(cost.getFxRateType())
                && !cost.getFxRateType().equals(existing.getFxRateType()))
        {
            existing.setFxRateType(cost.getFxRateType());
            fxAffected = true;
        }
        if (StringUtils.hasText(cost.getCostCategory()))
        {
            existing.setCostCategory(cost.getCostCategory());
        }
        if (cost.getSourceDocNo() != null)
        {
            existing.setSourceDocNo(cost.getSourceDocNo());
        }
        if (cost.getDescription() != null)
        {
            existing.setDescription(cost.getDescription());
        }
        if (cost.getQuantity() != null)
        {
            existing.setQuantity(cost.getQuantity());
        }
        if (cost.getUnitCode() != null)
        {
            existing.setUnitCode(cost.getUnitCode());
        }
        if (cost.getUnitPrice() != null)
        {
            existing.setUnitPrice(cost.getUnitPrice());
        }
        if (cost.getEvidenceFileId() != null)
        {
            existing.setEvidenceFileId(cost.getEvidenceFileId());
        }
        if (cost.getRemark() != null)
        {
            existing.setRemark(cost.getRemark());
        }
        validateCost(existing);
        if (fxAffected)
        {
            applyFxSnapshot(existing, project);
        }
        existing.setVersion(cost.getVersion());
        int rows = costRecordMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "成本记录");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmCost(Long id)
    {
        PmProjectCostRecord existing = getCostById(id);
        projectService.requireEditableProject(existing.getProjectId());
        if (!PmConstants.COST_DRAFT.equals(existing.getApprovalStatus()))
        {
            throw new ServiceException("仅草稿状态的成本可以确认");
        }
        existing.setApprovalStatus(PmConstants.COST_CONFIRMED);
        existing.setApprovedBy(SecurityUtils.getUserId());
        existing.setApprovedAt(LocalDateTime.now());
        int rows = costRecordMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "成本记录");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean voidCost(Long id, String reason)
    {
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("作废原因不能为空");
        }
        PmProjectCostRecord existing = getCostById(id);
        projectService.requireEditableProject(existing.getProjectId());
        if (PmConstants.COST_VOID.equals(existing.getApprovalStatus()))
        {
            throw new ServiceException("成本记录已作废");
        }
        if (!PmConstants.COST_DRAFT.equals(existing.getApprovalStatus())
                && !PmConstants.COST_CONFIRMED.equals(existing.getApprovalStatus()))
        {
            throw new ServiceException("当前状态不允许作废");
        }
        existing.setApprovalStatus(PmConstants.COST_VOID);
        existing.setRemark(reason);
        int rows = costRecordMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "成本记录");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCosts(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的成本记录");
        }
        for (Long id : ids)
        {
            PmProjectCostRecord existing = getCostById(id);
            if (!PmConstants.COST_DRAFT.equals(existing.getApprovalStatus()))
            {
                throw new ServiceException("仅草稿状态的成本可以删除，已确认的请作废");
            }
        }
        for (Long id : ids)
        {
            PmProjectCostRecord existing = getCostById(id);
            projectService.requireEditableProject(existing.getProjectId());
            costRecordMapper.deleteById(id);
        }
        return true;
    }

    @Override
    public PmBudgetUsageVO budgetUsage(Long projectId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireProjectReadAccess(projectId);
        // getProjectById 内部已做存在性校验（缺失即抛 ServiceException）
        return budgetUsageSupport.evaluateForProject(projectService.getProjectById(projectId));
    }

    /* ================= 内部方法 ================= */

    private void validateCost(PmProjectCostRecord cost)
    {
        if (!StringUtils.hasText(cost.getDescription()))
        {
            throw new ServiceException("成本说明不能为空");
        }
        if (cost.getAmount() == null || cost.getAmount().signum() < 0)
        {
            throw new ServiceException("成本金额不能为空且不能为负数");
        }
        if (cost.getCostDate() == null)
        {
            throw new ServiceException("成本发生日期不能为空");
        }
        if (cost.getCostDate().isAfter(LocalDate.now()))
        {
            throw new ServiceException("成本发生日期不能是未来日期");
        }
    }

    /**
     * 汇率快照：本位币直接 1:1；外币按业务日期命中汇率档案并冻结，
     * 本位币金额 = 原币金额 × 汇率，保留 4 位小数 HALF_UP。
     */
    private void applyFxSnapshot(PmProjectCostRecord cost, PmProject project)
    {
        String baseCurrency = baseCurrencyOf(project);
        if (!StringUtils.hasText(cost.getCurrency()))
        {
            cost.setCurrency(baseCurrency);
        }
        String rateType = StringUtils.hasText(cost.getFxRateType())
                ? cost.getFxRateType() : DEFAULT_RATE_TYPE;
        if (cost.getCurrency().equalsIgnoreCase(baseCurrency))
        {
            cost.setFxRate(BigDecimal.ONE);
            cost.setFxRateDate(cost.getCostDate());
            cost.setFxSource(FX_SOURCE_BASE);
            cost.setFxArchiveId(null);
            cost.setFxRateType(null);
            cost.setBaseAmount(cost.getAmount());
            return;
        }
        MdExchangeRate rate = exchangeRateService.selectEffectiveRate(cost.getCurrency(), baseCurrency,
                rateType, cost.getCostDate(), null);
        if (rate == null)
        {
            throw new ServiceException("该日期缺少 " + cost.getCurrency()
                    + " 汇率档案，请先在汇率管理中维护");
        }
        if (rate.getExchangeRate() == null)
        {
            throw new ServiceException("汇率档案缺少汇率值，请先在汇率管理中维护");
        }
        cost.setFxRate(rate.getExchangeRate());
        cost.setFxRateDate(rate.getEffectiveDate());
        cost.setFxSource(rate.getProviderCode());
        cost.setFxArchiveId(rate.getId());
        cost.setFxRateType(rateType);
        cost.setBaseAmount(cost.getAmount().multiply(rate.getExchangeRate())
                .setScale(BASE_AMOUNT_SCALE, RoundingMode.HALF_UP));
    }

    private String baseCurrencyOf(PmProject project)
    {
        return StringUtils.hasText(project.getBaseCurrency())
                ? project.getBaseCurrency() : DEFAULT_CURRENCY;
    }

    private LocalDate parseDate(String value, String label)
    {
        try
        {
            return LocalDate.parse(value);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException(label + "格式必须为 yyyy-MM-dd");
        }
    }
}
