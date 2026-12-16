package com.bory.gad.asset.service.impl.support;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 折旧冲销：把某个 NORMAL 批次已写入的累计折旧逐条反向回滚，并落一张 REVERSAL 批次。
 * <p>拆成独立 bean + REQUIRES_NEW：失败补偿路径要求「即使外层已回滚也要能写入冲销结果」。
 * 冲销批 {@code batch_type='REVERSAL'} 不参与 {@code uk_depreciation_active_period} 闸门，
 * 因此同一账期可以同时存在「被冲销的原批」与「冲销批」。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Component
public class AssetDepreciationReversalService
{
    private static final String RULE_CODE_DEPRECIATION = "ASSET_DEPRECIATION";
    private static final String BATCH_NORMAL = "NORMAL";
    private static final String BATCH_REVERSAL = "REVERSAL";
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_POSTED = "POSTED";
    private static final String STATUS_REVERSED = "REVERSED";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_SCRAPPED = "SCRAPPED";
    private static final String ENTRY_CHARGE = "CHARGE";
    private static final String ENTRY_REVERSAL = "REVERSAL";
    private static final String DEL_FLAG_DELETED = "2";

    @Autowired
    private AssetDepreciationMapper depreciationMapper;

    @Autowired
    private AssetDepreciationDetailMapper detailMapper;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    /**
     * 冲销一个正常批次。
     * <p>**顺序不能颠倒**：先写冲销批与负额明细，**最后**才把原批置终态。
     * 若先置终态，{@code period_active_key} 立刻变 NULL、账期闸门释放——一旦后续明细回滚失败，
     * 重跑会绕过闸门把同一期折旧再加一遍。反过来的顺序下，中途失败整个 REQUIRES_NEW 事务回滚，
     * 原批仍是 RUNNING/POSTED，闸门继续挡住重跑，等看门狗补偿。</p>
     *
     * @param targetStatus REVERSED（人工冲销，原批必须是 POSTED）或 FAILED（失败补偿）
     * @return 冲销批次 ID
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Long reverse(Long batchId, String targetStatus, String reason)
    {
        AssetDepreciation origin = batchId == null ? null : depreciationMapper.selectByIdForUpdate(batchId);
        if (origin == null)
        {
            throw new ServiceException("折旧批次不存在：" + batchId);
        }
        if (!BATCH_NORMAL.equals(origin.getBatchType()))
        {
            throw new ServiceException("冲销批次不能再被冲销：" + origin.getBatchNo());
        }
        boolean failedAlready = STATUS_FAILED.equals(origin.getBatchStatus());
        if (failedAlready)
        {
            // 失败批次重复补偿：已经冲销过就直接返回，保持幂等（看门狗可能重复扫到）
            if (origin.getReversedById() != null)
            {
                return origin.getReversedById();
            }
            if (!STATUS_FAILED.equals(targetStatus))
            {
                throw new ServiceException("失败批次只能由看门狗补偿：" + origin.getBatchNo());
            }
        }
        else
        {
            boolean running = STATUS_RUNNING.equals(origin.getBatchStatus());
            boolean posted = STATUS_POSTED.equals(origin.getBatchStatus());
            if (!running && !posted)
            {
                throw new ServiceException("批次状态不允许冲销：" + origin.getBatchNo() + " / " + origin.getBatchStatus());
            }
            // 人工冲销只认已完成的批次；执行中的批次可能是活着的另一个线程，抢冲会互相覆盖
            if (STATUS_REVERSED.equals(targetStatus) && !posted)
            {
                throw new ServiceException("执行中的批次不能人工冲销：" + origin.getBatchNo());
            }
            if (!STATUS_REVERSED.equals(targetStatus) && !STATUS_FAILED.equals(targetStatus))
            {
                throw new ServiceException("非法冲销目标状态：" + targetStatus);
            }
        }

        Date now = new Date();
        // 1) 先建冲销批（REVERSAL 不占账期闸门，此时原批的 period_active_key 还占着，不会撞唯一键）
        AssetDepreciation reversal = new AssetDepreciation();
        reversal.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        reversal.setPeriodMonth(origin.getPeriodMonth());
        reversal.setBatchNo(businessCodeService.generate(RULE_CODE_DEPRECIATION));
        reversal.setBatchType(BATCH_REVERSAL);
        reversal.setBatchStatus(STATUS_POSTED);
        reversal.setTriggerSource(origin.getTriggerSource());
        reversal.setAssetTotal(0);
        reversal.setProcessedCount(0);
        reversal.setAssetCount(0);
        reversal.setTotalDepreciationAmount(BigDecimal.ZERO);
        reversal.setStartTime(now);
        reversal.setFinishTime(now);
        reversal.setCostMillis(0L);
        reversal.setReversalOfId(batchId);
        reversal.setErrorMessage(reason);
        depreciationMapper.insert(reversal);

        // 2) 逐行反向：按 CHARGE 明细回滚资产累计折旧，并为每行落一条负额 REVERSAL 明细
        List<AssetDepreciationDetail> charges = detailMapper.selectList(
                new LambdaQueryWrapper<AssetDepreciationDetail>()
                        .eq(AssetDepreciationDetail::getDepreciationId, batchId)
                        .eq(AssetDepreciationDetail::getEntryType, ENTRY_CHARGE)
                        .orderByAsc(AssetDepreciationDetail::getAssetId));
        BigDecimal total = BigDecimal.ZERO;
        int lines = 0;
        for (AssetDepreciationDetail charge : charges)
        {
            BigDecimal reverseAmount = charge.getMonthDepreciationAmount().negate();
            // 默认沿用原行快照：资产已报废/已删除时不回写，只留负额明细供对账
            BigDecimal accumulatedAfter = charge.getAccumulatedAfter();
            BigDecimal netValueAfter = charge.getNetValueAfter();
            AssetInfo asset = assetInfoMapper.selectByIdForUpdate(charge.getAssetId());
            // spec §4.7：资产已报废/已删除时不回写，只留负额明细供对账
            if (asset != null && !DEL_FLAG_DELETED.equals(asset.getDelFlag())
                    && !STATUS_SCRAPPED.equals(asset.getAssetStatus()))
            {
                accumulatedAfter = nvl(asset.getAccumulatedDepreciation()).add(reverseAmount);
                // 历史脏数据可能让累计折旧减成负数，这里夹到 0，避免净值超过原值
                if (accumulatedAfter.signum() < 0)
                {
                    accumulatedAfter = BigDecimal.ZERO;
                }
                netValueAfter = asset.getOriginalValue().subtract(accumulatedAfter);
                if (assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                        .eq(AssetInfo::getId, asset.getId())
                        .set(AssetInfo::getAccumulatedDepreciation, accumulatedAfter)
                        .set(AssetInfo::getNetValue, netValueAfter)
                        .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                        .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                        .set(AssetInfo::getGmtModified, now)) <= 0)
                {
                    throw new ServiceException("资产不存在或已删除：" + charge.getAssetId());
                }
            }

            AssetDepreciationDetail line = new AssetDepreciationDetail();
            line.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
            line.setDepreciationId(reversal.getId());
            line.setPeriodMonth(charge.getPeriodMonth());
            line.setAssetId(charge.getAssetId());
            line.setAssetCode(charge.getAssetCode());
            line.setAssetName(charge.getAssetName());
            line.setOriginalValue(charge.getOriginalValue());
            line.setEntryType(ENTRY_REVERSAL);
            line.setReversalOfDetailId(charge.getId());
            line.setMonthDepreciationAmount(reverseAmount);
            line.setAccumulatedAfter(accumulatedAfter);
            line.setNetValueAfter(netValueAfter);
            detailMapper.insert(line);

            total = total.add(reverseAmount);
            lines++;
        }

        // 3) 回填冲销批汇总（asset_total 用冲销行数，不是原批的候选数）
        if (depreciationMapper.update(null, new LambdaUpdateWrapper<AssetDepreciation>()
                .eq(AssetDepreciation::getId, reversal.getId())
                .set(AssetDepreciation::getAssetTotal, lines)
                .set(AssetDepreciation::getProcessedCount, lines)
                .set(AssetDepreciation::getAssetCount, lines)
                .set(AssetDepreciation::getTotalDepreciationAmount, total)
                .set(AssetDepreciation::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetDepreciation::getGmtModified, now)) <= 0)
        {
            throw new ServiceException("冲销批次回写失败：" + reversal.getId());
        }

        // 4) 最后才把原批置终态：period_active_key 随之变 NULL，账期闸门在此刻释放
        if (depreciationMapper.update(null, new LambdaUpdateWrapper<AssetDepreciation>()
                .eq(AssetDepreciation::getId, batchId)
                .set(AssetDepreciation::getBatchStatus, targetStatus)
                .set(AssetDepreciation::getErrorMessage, reason)
                .set(AssetDepreciation::getReversedById, reversal.getId())
                .set(AssetDepreciation::getFinishTime, now)
                .set(AssetDepreciation::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetDepreciation::getGmtModified, now)) <= 0)
        {
            throw new ServiceException("批次状态已变化，冲销中止：" + origin.getBatchNo());
        }
        return reversal.getId();
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }
}
