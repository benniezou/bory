package com.bory.gad.asset.service.impl.support;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetDepreciation;
import com.bory.gad.asset.mapper.AssetDepreciationMapper;
import com.bory.gad.asset.service.impl.AssetAuditSupport;
import com.bory.common.exception.ServiceException;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 折旧批次闸门：建 RUNNING 批次与收尾 POSTED 各自独立事务，让 RUNNING 状态对外可见。
 *
 * @author bory
 * @date 2026-12-04
 */
@Component
public class AssetDepreciationBatchGuard
{
    private static final String RULE_CODE_DEPRECIATION = "ASSET_DEPRECIATION";
    private static final String BATCH_NORMAL = "NORMAL";
    private static final String BATCH_RUNNING = "RUNNING";
    private static final String BATCH_POSTED = "POSTED";

    @Autowired
    private AssetDepreciationMapper depreciationMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public AssetDepreciation createRunning(String periodMonth, int assetTotal, String triggerSource, Long jobId)
    {
        // 账期闸门按「公司 + 期间」判定：只挡同期重复计提，不挡后续期间
        long active = depreciationMapper.selectCount(new LambdaQueryWrapper<AssetDepreciation>()
                .eq(AssetDepreciation::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetDepreciation::getPeriodMonth, periodMonth)
                .eq(AssetDepreciation::getBatchType, BATCH_NORMAL)
                .in(AssetDepreciation::getBatchStatus, BATCH_RUNNING, BATCH_POSTED));
        if (active > 0)
        {
            throw new ServiceException("本期已计提：" + periodMonth);
        }
        AssetDepreciation batch = new AssetDepreciation();
        batch.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        batch.setPeriodMonth(periodMonth);
        batch.setBatchNo(businessCodeService.generate(RULE_CODE_DEPRECIATION));
        batch.setBatchType(BATCH_NORMAL);
        batch.setBatchStatus(BATCH_RUNNING);
        batch.setTriggerSource(triggerSource);
        batch.setJobId(jobId);
        batch.setAssetTotal(assetTotal);
        batch.setProcessedCount(0);
        batch.setAssetCount(0);
        batch.setTotalDepreciationAmount(BigDecimal.ZERO);
        batch.setStartTime(new Date());
        try
        {
            depreciationMapper.insert(batch);
        }
        catch (DuplicateKeyException e)
        {
            // 并发越过预检时由 uk_depreciation_active_period 兜底
            throw new ServiceException("本期已计提：" + periodMonth);
        }
        return batch;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void finalizePosted(Long batchId, int chargedCount, BigDecimal total, Date startTime)
    {
        Date now = new Date();
        // 状态谓词：批次已被看门狗/人工置终态时不得翻回 POSTED，否则会顶着重放账期撞唯一键
        if (depreciationMapper.update(null, new LambdaUpdateWrapper<AssetDepreciation>()
                .eq(AssetDepreciation::getId, batchId)
                .eq(AssetDepreciation::getBatchStatus, BATCH_RUNNING)
                .set(AssetDepreciation::getBatchStatus, BATCH_POSTED)
                .set(AssetDepreciation::getAssetCount, chargedCount)
                .set(AssetDepreciation::getTotalDepreciationAmount, total)
                .set(AssetDepreciation::getFinishTime, now)
                .set(AssetDepreciation::getCostMillis, startTime == null ? null : now.getTime() - startTime.getTime())
                .set(AssetDepreciation::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetDepreciation::getGmtModified, now)) <= 0)
        {
            throw new ServiceException("折旧批次已非执行中，放弃收尾：" + batchId);
        }
    }
}
