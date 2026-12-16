package com.bory.gad.asset.service.impl.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetDepreciation;
import com.bory.gad.asset.domain.AssetDepreciationDetail;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.gad.asset.mapper.AssetDepreciationMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.service.impl.AssetAuditSupport;
import com.bory.common.exception.ServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 折旧分页处理器：一页资产 + 进度回填在同一个 REQUIRES_NEW 事务内提交。
 * <p>拆成独立 bean 而不是本类私有方法，因为 @Transactional 在 self-invocation 下不生效。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Component
public class AssetDepreciationChunkProcessor
{
    private static final String DEL_FLAG_DELETED = "2";
    private static final String BATCH_RUNNING = "RUNNING";

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetDepreciationDetailMapper detailMapper;

    @Autowired
    private AssetDepreciationMapper depreciationMapper;

    /** 一页处理结果：进度与累计值都向外带，避免外层重新聚合 */
    public record ChunkResult(int processedAfter, int chargedAfter, BigDecimal totalAfter, Long lastAssetId)
    {
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public ChunkResult processChunk(Long batchId, String periodMonth, LocalDate periodEnd,
            List<AssetInfo> page, int processedBefore, int chargedBefore, BigDecimal totalBefore)
    {
        int processed = processedBefore;
        int charged = chargedBefore;
        BigDecimal total = totalBefore;
        Long lastAssetId = null;
        for (AssetInfo candidate : page)
        {
            // 游标取本页最后一个候选（含被跳过的），否则整页跳过时游标不前进
            lastAssetId = candidate.getId();
            processed++;
            // 行锁重读：跨期间并发计提/报废/删除时以锁内快照为准
            AssetInfo asset = assetInfoMapper.selectByIdForUpdate(candidate.getId());
            if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag())
                    || !AssetDepreciationCalculator.eligible(asset, periodEnd))
            {
                continue;
            }
            BigDecimal monthly = AssetDepreciationCalculator.monthlyAmount(asset);
            if (monthly == null)
            {
                continue;
            }
            BigDecimal accumulatedAfter = nvl(asset.getAccumulatedDepreciation()).add(monthly);
            BigDecimal netValueAfter = asset.getOriginalValue().subtract(accumulatedAfter);
            // 稀疏 update：只写折旧列与审计列，不整行回写
            if (assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                    .eq(AssetInfo::getId, asset.getId())
                    .set(AssetInfo::getAccumulatedDepreciation, accumulatedAfter)
                    .set(AssetInfo::getNetValue, netValueAfter)
                    .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                    .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                    .set(AssetInfo::getGmtModified, new Date())) <= 0)
            {
                throw new ServiceException("资产不存在或已删除：" + asset.getId());
            }

            AssetDepreciationDetail detail = new AssetDepreciationDetail();
            detail.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
            detail.setDepreciationId(batchId);
            detail.setPeriodMonth(periodMonth);
            detail.setAssetId(asset.getId());
            detail.setAssetCode(asset.getAssetCode());
            detail.setAssetName(asset.getAssetName());
            detail.setOriginalValue(asset.getOriginalValue());
            detail.setEntryType("CHARGE");
            detail.setMonthDepreciationAmount(monthly);
            detail.setAccumulatedAfter(accumulatedAfter);
            detail.setNetValueAfter(netValueAfter);
            detailMapper.insert(detail);

            total = total.add(monthly);
            charged++;
        }

        // 进度与数据同事务：不会出现「数据写了进度没写」；
        // 状态谓词挡住「看门狗已把超时批冲销为 FAILED 后，生产线程还活着继续写」——此时整页回滚
        if (depreciationMapper.update(null, new LambdaUpdateWrapper<AssetDepreciation>()
                .eq(AssetDepreciation::getId, batchId)
                .eq(AssetDepreciation::getBatchStatus, BATCH_RUNNING)
                .set(AssetDepreciation::getProcessedCount, processed)
                .set(AssetDepreciation::getLastAssetId, lastAssetId)
                .set(AssetDepreciation::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetDepreciation::getGmtModified, new Date())) <= 0)
        {
            throw new ServiceException("折旧批次已非执行中，本页回滚：" + batchId);
        }
        return new ChunkResult(processed, charged, total, lastAssetId);
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }
}
