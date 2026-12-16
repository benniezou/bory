package com.bory.gad.asset.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetDepreciation;
import com.bory.gad.asset.domain.AssetDepreciationDetail;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.dto.AssetDepreciationPreviewDTO;
import com.bory.gad.asset.domain.vo.AssetDepreciationDetailVO;
import com.bory.gad.asset.domain.vo.AssetDepreciationPreviewVO;
import com.bory.gad.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.gad.asset.mapper.AssetDepreciationMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.service.IAssetDepreciationService;
import com.bory.gad.asset.service.impl.support.AssetDepreciationBatchGuard;
import com.bory.gad.asset.service.impl.support.AssetDepreciationCalculator;
import com.bory.gad.asset.service.impl.support.AssetDepreciationChunkProcessor;
import com.bory.gad.asset.service.impl.support.AssetDepreciationReversalService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 月度折旧服务实现
 * <p>
 * 口径（design §4.6）：直线法月折旧 =（原值 - 净残值）/ 寿命月数，保留两位 HALF_UP；
 * 当月折旧额封顶剩余可提额，净值不低于净残值；当月启用不按天折算，按整月计提；
 * 已提足、非直线法、已报废、启用日期晚于期末的资产跳过。
 * 分批计提：外层编排不开事务（RUNNING 批次需对外可见），每页由 ChunkProcessor 的 REQUIRES_NEW 提交。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class AssetDepreciationServiceImpl implements IAssetDepreciationService
{
    private static final Logger log = LoggerFactory.getLogger(AssetDepreciationServiceImpl.class);

    private static final String STATUS_SCRAPPED = "SCRAPPED";

    private static final String METHOD_STRAIGHT_LINE = "STRAIGHT_LINE";

    /** 每页资产数：事务控制在 200 行内，兼顶看门狗超时识别粒度 */
    private static final int CHUNK_SIZE = 200;

    private static final String TRIGGER_MANUAL = "MANUAL";

    private static final String TRIGGER_SCHEDULED = "SCHEDULED";

    /** 试算明细行数上限（spec §4.5：超出时只返回前 500 行，汇总仍按全量） */
    private static final int PREVIEW_LINE_LIMIT = 500;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetDepreciationMapper depreciationMapper;

    @Autowired
    private AssetDepreciationDetailMapper detailMapper;

    @Autowired
    private AssetDepreciationBatchGuard batchGuard;

    @Autowired
    private AssetDepreciationChunkProcessor chunkProcessor;

    @Autowired
    private AssetDepreciationReversalService reversalService;

    @Override
    public String runDepreciation(String periodMonth)
    {
        return runInternal(periodMonth, TRIGGER_MANUAL);
    }

    @Override
    public String runScheduled(String periodMonth)
    {
        return runInternal(periodMonth, TRIGGER_SCHEDULED);
    }

    /**
     * 分批计提编排。
     * <p>**本方法不能加 @Transactional**：外层一旦开启事务，RUNNING 批次对外不可见，
     * 看门狗永远扫不到；分批提交也失去意义。每页的原子性由 ChunkProcessor 的 REQUIRES_NEW 保证。</p>
     */
    private String runInternal(String periodMonth, String triggerSource)
    {
        YearMonth period = parsePeriod(periodMonth);
        if (period.isAfter(YearMonth.now(AssetConstants.BIZ_ZONE)))
        {
            throw new ServiceException("计提期间不能晚于当前月");
        }
        LocalDate periodEnd = period.atEndOfMonth();
        List<AssetInfo> candidates = loadCandidates(periodEnd);
        // 先查后建：asset_total 需要候选数才能写进批次行
        AssetDepreciation batch = batchGuard.createRunning(period.toString(), candidates.size(), triggerSource, null);
        int charged = 0;
        BigDecimal total = BigDecimal.ZERO;
        int processed = 0;
        try
        {
            for (int from = 0; from < candidates.size(); from += CHUNK_SIZE)
            {
                List<AssetInfo> page = candidates.subList(from, Math.min(from + CHUNK_SIZE, candidates.size()));
                AssetDepreciationChunkProcessor.ChunkResult result = chunkProcessor.processChunk(
                        batch.getId(), period.toString(), periodEnd, page, processed, charged, total);
                processed = result.processedAfter();
                charged = result.chargedAfter();
                total = result.totalAfter();
            }
            batchGuard.finalizePosted(batch.getId(), charged, total, batch.getStartTime());
        }
        catch (RuntimeException e)
        {
            // 已提交的页必须被冲销，否则半批数据会污染累计折旧
            try
            {
                reversalService.reverse(batch.getId(), "FAILED", "执行失败自动回滚");
            }
            catch (RuntimeException compensationFailure)
            {
                log.error("折旧批次[{}]失败后自动冲销也失败，留给看门狗处理", batch.getId(), compensationFailure);
            }
            throw e;
        }
        return batch.getBatchNo();
    }

    @Override
    public AssetDepreciationPreviewVO preview(AssetDepreciationPreviewDTO dto)
    {
        YearMonth period = parsePeriod(dto == null ? null : dto.getPeriodMonth());
        if (period.isAfter(YearMonth.now(AssetConstants.BIZ_ZONE)))
        {
            throw new ServiceException("计提期间不能晚于当前月");
        }
        List<AssetInfo> candidates = loadCandidates(period.atEndOfMonth());
        AssetDepreciationPreviewVO vo = new AssetDepreciationPreviewVO();
        vo.setPeriodMonth(period.toString());
        vo.setAssetTotal(candidates.size());
        BigDecimal total = BigDecimal.ZERO;
        List<AssetDepreciationPreviewVO.Line> lines = new ArrayList<>();
        int eligible = 0;
        for (AssetInfo asset : candidates)
        {
            // 合格判定复用计算器（含报废/方法/寿命/启用日期），保证与正式计提同口径
            if (!AssetDepreciationCalculator.eligible(asset, period.atEndOfMonth()))
            {
                continue;
            }
            BigDecimal monthly = AssetDepreciationCalculator.monthlyAmount(asset);
            eligible++;
            total = total.add(monthly);
            if (lines.size() >= PREVIEW_LINE_LIMIT)
            {
                continue;
            }
            BigDecimal accumulatedAfter = nvl(asset.getAccumulatedDepreciation()).add(monthly);
            AssetDepreciationPreviewVO.Line line = new AssetDepreciationPreviewVO.Line();
            line.setAssetId(asset.getId());
            line.setAssetCode(asset.getAssetCode());
            line.setAssetName(asset.getAssetName());
            line.setAssetCategory(asset.getAssetCategory());
            line.setOriginalValue(asset.getOriginalValue());
            line.setAccumulatedBefore(nvl(asset.getAccumulatedDepreciation()));
            line.setMonthAmount(monthly);
            line.setAccumulatedAfter(accumulatedAfter);
            line.setNetValueAfter(asset.getOriginalValue().subtract(accumulatedAfter));
            lines.add(line);
        }
        vo.setEligibleCount(eligible);
        vo.setSkipCount(candidates.size() - eligible);
        vo.setTotalAmount(total);
        vo.setTruncated(eligible > lines.size());
        vo.setLines(lines);
        return vo;
    }

    @Override
    public IPage<AssetDepreciation> selectBatchPage(Page<AssetDepreciation> page, AssetDepreciation query)
    {
        LambdaQueryWrapper<AssetDepreciation> wrapper = new LambdaQueryWrapper<AssetDepreciation>()
                .eq(AssetDepreciation::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID);
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getBatchNo()))
            {
                wrapper.like(AssetDepreciation::getBatchNo, query.getBatchNo().trim());
            }
            if (StringUtils.isNotEmpty(query.getPeriodMonth()))
            {
                wrapper.eq(AssetDepreciation::getPeriodMonth, query.getPeriodMonth().trim());
            }
            if (StringUtils.isNotEmpty(query.getBatchStatus()))
            {
                wrapper.eq(AssetDepreciation::getBatchStatus, query.getBatchStatus());
            }
            // 日期范围沿用 beginTime/endTime 键名，按创建时间过滤；结束日按次日零点开区间
            Map<String, Object> params = query.getParams();
            Date begin = toDateSafely(params.get("beginTime"));
            Date end = toDateSafely(params.get("endTime"));
            if (begin != null)
            {
                wrapper.ge(AssetDepreciation::getGmtCreate, begin);
            }
            if (end != null)
            {
                wrapper.lt(AssetDepreciation::getGmtCreate, endExclusive(end));
            }
        }
        wrapper.orderByDesc(AssetDepreciation::getPeriodMonth).orderByDesc(AssetDepreciation::getId);
        return depreciationMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetDepreciationDetailVO selectBatchDetail(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("折旧批次不能为空");
        }
        AssetDepreciation batch = depreciationMapper.selectOne(new LambdaQueryWrapper<AssetDepreciation>()
                .eq(AssetDepreciation::getId, id)
                .eq(AssetDepreciation::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID));
        if (batch == null)
        {
            throw new ServiceException("折旧批次不存在：" + id);
        }
        List<AssetDepreciationDetail> details = detailMapper.selectList(
                new LambdaQueryWrapper<AssetDepreciationDetail>()
                        .eq(AssetDepreciationDetail::getDepreciationId, id)
                        .eq(AssetDepreciationDetail::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                        .orderByAsc(AssetDepreciationDetail::getAssetCode)
                        .orderByAsc(AssetDepreciationDetail::getId));
        AssetDepreciationDetailVO vo = new AssetDepreciationDetailVO();
        vo.setBatch(batch);
        vo.setDetails(details);
        return vo;
    }

    @Override
    public Long reverse(Long batchId, String reason)
    {
        if (reason == null || reason.trim().isEmpty())
        {
            throw new ServiceException("冲销原因不能为空");
        }
        // 长度按原始串判定，与 DTO 的 @Size(200) 同口径（trim 只影响判空与落库）
        if (reason.length() > 200)
        {
            throw new ServiceException("冲销原因不能超过 200 字");
        }
        return reversalService.reverse(batchId, "REVERSED", reason.trim());
    }

    /** 解析 YYYY-MM，非法格式统一业务文案 */
    private static YearMonth parsePeriod(String periodMonth)
    {
        if (StringUtils.isEmpty(periodMonth))
        {
            throw new ServiceException("计提期间格式必须为 YYYY-MM：" + periodMonth);
        }
        try
        {
            return YearMonth.parse(periodMonth.trim());
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException("计提期间格式必须为 YYYY-MM：" + periodMonth);
        }
    }

    /** 安全地把 params 中的日期值（字符串或 Date）解析为 Date，解析失败返回 null */
    private static Date toDateSafely(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Date)
        {
            return (Date) value;
        }
        return DateUtils.parseDate(value);
    }

    /** 结束日期按「次日零点开区间」处理，避免 yyyy-MM-dd 解析成当日 00:00 后漏掉当天记录 */
    private static Date endExclusive(Date end)
    {
        return Date.from(end.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate().plusDays(1)
                .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
    }

    /**
     * 候选资产：未报废 + 直线法 + 寿命为正，按 id 升序固定加锁顺序；启用日期在 Java 侧按期末过滤。
     * <p>只读，不加事务；试算与正式计提共用同一口径（计提侧再经行锁重读复核）。</p>
     */
    private List<AssetInfo> loadCandidates(LocalDate periodEnd)
    {
        List<AssetInfo> candidates = assetInfoMapper.selectList(new LambdaQueryWrapper<AssetInfo>()
                .eq(AssetInfo::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .ne(AssetInfo::getAssetStatus, STATUS_SCRAPPED)
                .eq(AssetInfo::getDepreciationMethod, METHOD_STRAIGHT_LINE)
                .gt(AssetInfo::getUsefulLifeMonths, 0)
                .orderByAsc(AssetInfo::getId));
        return candidates.stream()
                .filter(asset -> asset.getEnableDate() == null || !asset.getEnableDate().isAfter(periodEnd))
                .collect(Collectors.toList());
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }
}
