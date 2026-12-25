package com.bory.eam.mold.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.MoldLifeRecord;
import com.bory.eam.mold.domain.MoldStatusLog;
import com.bory.eam.mold.domain.MoldTypeConfig;
import com.bory.eam.mold.domain.dto.AdjustLifeDTO;
import com.bory.eam.mold.domain.dto.ChangeDesignLifeDTO;
import com.bory.eam.mold.domain.dto.MoldLifeRecordQuery;
import com.bory.eam.mold.domain.dto.MoldWarningQuery;
import com.bory.eam.mold.domain.dto.ReleaseLifeDTO;
import com.bory.eam.mold.domain.vo.MoldLifeRecordVO;
import com.bory.eam.mold.domain.vo.WarningRefreshResult;
import com.bory.eam.mold.enums.MoldStatusEnum;
import com.bory.eam.mold.mapper.MoldLifeRecordMapper;
import com.bory.eam.mold.mapper.MoldMapper;
import com.bory.eam.mold.mapper.MoldStatusLogMapper;
import com.bory.eam.mold.service.IMoldLifeService;
import com.bory.eam.mold.service.IMoldStateService;
import com.bory.eam.mold.service.IMoldTypeConfigService;
import com.bory.eam.mold.support.MoldLifeLevels;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模具寿命服务实现（design §5.4 调整与放行 / §7.3 台账与预警 / §9 预警刷新）
 * <p>
 * 调整/设计寿命修改/放行固定先锁 mold 行再校验；寿命列统一经
 * {@link MoldLifeLevels} 计算，与下模结算同口径。状态变更一律走
 * {@link IMoldStateService}，非状态迁移的操作（调整留痕、设计基线变更、
 * 额度仍不足的放行）以 before==after 写 mold_status_log。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldLifeServiceImpl implements IMoldLifeService
{
    private static final Logger log = LoggerFactory.getLogger(MoldLifeServiceImpl.class);

    /** 台账变动类型：人工调整（design §4.2.5） */
    private static final String CHANGE_TYPE_ADJUST = "ADJUST";

    /** 状态日志与台账来源：手工操作 */
    private static final String SOURCE_MANUAL = "MANUAL";

    /** 定时任务的操作人快照（无登录上下文，operator_id 留空） */
    private static final String SYSTEM_OPERATOR = "system";

    /** 预警排序：CRITICAL → ALARM → WARNING，同等级按寿命比例降序 */
    private static final String WARNING_ORDER_SQL =
            "ORDER BY FIELD(life_warning_level, 'CRITICAL', 'ALARM', 'WARNING') ASC, life_rate DESC, id DESC";

    /**
     * 兜底锁定允许的状态：状态机只有 AVAILABLE/REPAIRING → LOCKED
     * （design §4.3）；IN_USE 由下模判定，MAINTENANCE 等保养验收后走可用再判。
     */
    private static final Set<String> LOCKABLE_STATUSES = Set.of(
            MoldStatusEnum.AVAILABLE.name(), MoldStatusEnum.REPAIRING.name());

    @Autowired
    private MoldMapper moldMapper;

    @Autowired
    private MoldLifeRecordMapper moldLifeRecordMapper;

    @Autowired
    private MoldStatusLogMapper moldStatusLogMapper;

    @Autowired
    private IMoldStateService moldStateService;

    @Autowired
    private IMoldTypeConfigService moldTypeConfigService;

    @Override
    public IPage<MoldLifeRecordVO> selectRecordPage(Page<MoldLifeRecord> page, MoldLifeRecordQuery query)
    {
        LambdaQueryWrapper<MoldLifeRecord> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (query.getMoldId() != null)
            {
                wrapper.eq(MoldLifeRecord::getMoldId, query.getMoldId());
            }
            if (StringUtils.isNotEmpty(query.getChangeType()))
            {
                wrapper.eq(MoldLifeRecord::getChangeType, query.getChangeType().trim());
            }
            if (StringUtils.isNotEmpty(query.getBeginTime()))
            {
                wrapper.ge(MoldLifeRecord::getCreateTime,
                        DateUtils.toDate(parseDay(query.getBeginTime(), "开始日期")));
            }
            if (StringUtils.isNotEmpty(query.getEndTime()))
            {
                // 结束日期按「次日 00:00 之前」过滤，等价于当天 23:59:59 闭区间
                wrapper.lt(MoldLifeRecord::getCreateTime,
                        DateUtils.toDate(parseDay(query.getEndTime(), "结束日期").plusDays(1)));
            }
        }
        wrapper.orderByDesc(MoldLifeRecord::getCreateTime).orderByDesc(MoldLifeRecord::getId);
        IPage<MoldLifeRecord> result = moldLifeRecordMapper.selectPage(page, wrapper);
        Map<Long, Mold> molds = loadMoldBrief(result.getRecords());
        return result.convert(record -> toRecordVo(record, molds));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MoldLifeRecord adjustLife(AdjustLifeDTO dto, String operator)
    {
        // 1. 锁模具后校验：报废不可再动，调整后累计寿命不得为负（design §5.4）
        Mold mold = requireMoldForUpdate(dto.getMoldId());
        if (MoldStatusEnum.SCRAPPED.name().equals(mold.getStatus()))
        {
            throw new ServiceException("模具已报废，不能调整寿命");
        }
        BigDecimal changeQty = dto.getChangeQty();
        if (changeQty == null || changeQty.signum() == 0)
        {
            throw new ServiceException("调整数量不能为0");
        }
        BigDecimal beforeLife = nullToZero(mold.getCurrentLife());
        BigDecimal afterLife = beforeLife.add(changeQty);
        if (afterLife.signum() < 0)
        {
            throw new ServiceException("调整后累计寿命不能为负数（当前 " + plain(beforeLife)
                    + "，调整 " + plain(changeQty) + "）");
        }

        // 2. 写 ADJUST:<雪花ID> 台账：id 预生成，idem_key 与主键同源，uk_life_idem 兜底
        MoldLifeRecord record = new MoldLifeRecord();
        record.setId(IdWorker.getId());
        record.setMoldId(mold.getId());
        record.setIdemKey("ADJUST:" + record.getId());
        record.setChangeType(CHANGE_TYPE_ADJUST);
        record.setSourceType(SOURCE_MANUAL);
        record.setSourceRef("ADJUST:" + record.getId());
        record.setChangeQty(changeQty);
        record.setBeforeLife(beforeLife);
        record.setAfterLife(afterLife);
        record.setLifeMethod(mold.getLifeMethod());
        record.setReason(dto.getReason().trim());
        record.setOperatorId(currentUserIdQuietly());
        record.setCreateBy(operator);
        record.setCreateTime(new Date());
        try
        {
            moldLifeRecordMapper.insert(record);
        }
        catch (DuplicateKeyException e)
        {
            // 雪花ID碰撞概率可忽略；仍撞 uk_life_idem 说明存在异常并发，不泄露 SQL 原文
            throw new ServiceException("寿命调整台账写入冲突，请重试");
        }

        // 3. 回写寿命列；不自动解锁（LOCKED 需走放行，design §5.4）
        updateCurrentLife(mold, afterLife, operator);
        return record;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Mold changeDesignLife(ChangeDesignLifeDTO dto, String operator)
    {
        Mold mold = requireMoldForUpdate(dto.getMoldId());
        if (MoldStatusEnum.SCRAPPED.name().equals(mold.getStatus()))
        {
            throw new ServiceException("模具已报废，不能修改设计寿命");
        }
        BigDecimal designLife = dto.getDesignLife();
        if (designLife == null || designLife.signum() <= 0)
        {
            throw new ServiceException("设计寿命必须大于0");
        }
        BigDecimal beforeDesign = mold.getDesignLife();
        if (beforeDesign != null && beforeDesign.compareTo(designLife) == 0)
        {
            // 幂等：基线与数值都没变，不重复写留痕日志
            return mold;
        }

        // 按新基线重算剩余/比例/提醒值/等级；不改变状态（不自动解锁）
        MoldTypeConfig typeConfig = findTypeConfig(mold.getTypeCode());
        BigDecimal currentLife = nullToZero(mold.getCurrentLife());
        BigDecimal remainingLife = designLife.subtract(currentLife);
        BigDecimal lifeRate = MoldLifeLevels.rate(currentLife, designLife);
        String warningLevel = MoldLifeLevels.resolve(typeConfig, lifeRate);
        BigDecimal warningLife = MoldLifeLevels.warningLife(designLife, typeConfig);

        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, mold.getId())
                .set(Mold::getDesignLife, designLife)
                .set(Mold::getWarningLife, warningLife)
                .set(Mold::getRemainingLife, remainingLife)
                .set(Mold::getLifeRate, lifeRate)
                .set(Mold::getLifeWarningLevel, warningLevel)
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        if (moldMapper.update(null, update) <= 0)
        {
            throw new ServiceException("模具不存在或已删除：" + mold.getId());
        }

        // 设计基线变更不属于状态迁移：before==after 写状态日志留痕（design §10.2）
        writeStatusLog(mold, "设计寿命调整：" + plain(beforeDesign) + " → " + plain(designLife)
                + "（累计寿命 " + plain(currentLife) + "）；原因：" + dto.getReason().trim(), operator);

        mold.setDesignLife(designLife);
        mold.setWarningLife(warningLife);
        mold.setRemainingLife(remainingLife);
        mold.setLifeRate(lifeRate);
        mold.setLifeWarningLevel(warningLevel);
        return mold;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Mold releaseLife(Long moldId, ReleaseLifeDTO dto, String operator)
    {
        Mold mold = requireMoldForUpdate(moldId);
        if (MoldStatusEnum.SCRAPPED.name().equals(mold.getStatus()))
        {
            throw new ServiceException("模具已报废，不能放行寿命");
        }
        BigDecimal qty = dto.getQty();
        if (qty == null || qty.signum() <= 0)
        {
            throw new ServiceException("放行数量必须大于0");
        }
        BigDecimal beforeRelease = nullToZero(mold.getLifeReleaseQty());
        BigDecimal afterRelease = beforeRelease.add(qty);

        // 1. 额度总是累加：多次放行按累计值判定是否足够（design §5.4）
        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, mold.getId())
                .set(Mold::getLifeReleaseQty, afterRelease)
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        if (moldMapper.update(null, update) <= 0)
        {
            throw new ServiceException("模具不存在或已删除：" + mold.getId());
        }
        mold.setLifeReleaseQty(afterRelease);

        // 2. 状态日志必须含放行量/审批人/原因（design §5.4 / §10.2）
        String reason = "超寿命放行 +" + plain(qty) + "（累计放行 " + plain(afterRelease)
                + "）；审批人：" + operator + "；原因：" + dto.getReason().trim();
        BigDecimal designLife = nullToZero(mold.getDesignLife());
        BigDecimal currentLife = nullToZero(mold.getCurrentLife());
        boolean covered = currentLife.compareTo(designLife.add(afterRelease)) < 0;
        if (MoldStatusEnum.LOCKED.name().equals(mold.getStatus()) && covered)
        {
            moldStateService.changeStatus(mold.getId(), MoldStatusEnum.AVAILABLE.name(),
                    SOURCE_MANUAL, null, reason, operator);
            mold.setStatus(MoldStatusEnum.AVAILABLE.name());
            return mold;
        }

        // 3. 未解锁场景（非锁定态或额度仍不足）也要留痕，避免放行只改额度没有审计
        String detail;
        if (!MoldStatusEnum.LOCKED.name().equals(mold.getStatus()))
        {
            detail = "；当前状态「" + MoldStatusEnum.labelOf(mold.getStatus()) + "」无需解锁";
        }
        else
        {
            detail = "；额度仍不足（累计寿命 " + plain(currentLife) + " ≥ 设计寿命 " + plain(designLife)
                    + " + 累计放行 " + plain(afterRelease) + "），保持锁定";
        }
        writeStatusLog(mold, reason + detail, operator);
        return mold;
    }

    @Override
    public IPage<Mold> selectWarningPage(Page<Mold> page, MoldWarningQuery query)
    {
        LambdaQueryWrapper<Mold> wrapper = new LambdaQueryWrapper<>();
        // 报废模具不再产生预警；停用模具仍保留（可能处于维修/保养中）
        wrapper.ne(Mold::getStatus, MoldStatusEnum.SCRAPPED.name());
        String level = query == null ? null : query.getLifeWarningLevel();
        if (StringUtils.isNotEmpty(level))
        {
            wrapper.eq(Mold::getLifeWarningLevel, level.trim());
        }
        else
        {
            // 默认只看有预警的模具（design §7.3）
            wrapper.in(Mold::getLifeWarningLevel,
                    MoldLifeLevels.WARNING, MoldLifeLevels.ALARM, MoldLifeLevels.CRITICAL);
        }
        if (query != null && StringUtils.isNotEmpty(query.getKeyword()))
        {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(Mold::getMoldCode, keyword).or().like(Mold::getMoldName, keyword));
        }
        wrapper.last(WARNING_ORDER_SQL);
        return moldMapper.selectPage(page, wrapper);
    }

    /**
     * 预警刷新（design §9）：逐条处理、单条失败不影响其他模具；等级未变不更新，
     * 状态已锁定不再写日志（changeStatus 同状态幂等），重复执行结果一致。
     */
    @Override
    public WarningRefreshResult refreshWarningLevels()
    {
        List<Mold> molds = moldMapper.selectList(new LambdaQueryWrapper<Mold>()
                .ne(Mold::getStatus, MoldStatusEnum.SCRAPPED.name()));
        Map<String, MoldTypeConfig> typeConfigs = loadTypeConfigs();
        int scanned = 0;
        int levelUpdated = 0;
        int locked = 0;
        for (Mold mold : molds)
        {
            scanned++;
            try
            {
                BigDecimal designLife = nullToZero(mold.getDesignLife());
                if (designLife.signum() <= 0)
                {
                    // 分母缺失无法计算比例（建档校验应已阻止），跳过避免误锁
                    continue;
                }
                BigDecimal currentLife = nullToZero(mold.getCurrentLife());
                BigDecimal lifeRate = MoldLifeLevels.rate(currentLife, designLife);
                String level = MoldLifeLevels.resolve(typeConfigs.get(mold.getTypeCode()), lifeRate);
                if (!level.equals(mold.getLifeWarningLevel()))
                {
                    updateWarningLevel(mold.getId(), lifeRate, level);
                    levelUpdated++;
                }
                if (overrun(currentLife, designLife, mold.getLifeReleaseQty())
                        && LOCKABLE_STATUSES.contains(mold.getStatus()))
                {
                    moldStateService.changeStatus(mold.getId(), MoldStatusEnum.LOCKED.name(),
                            SOURCE_MANUAL, null,
                            "预警刷新兜底锁定：累计寿命 " + plain(currentLife) + " ≥ 设计寿命 "
                                    + plain(designLife) + " + 累计放行 "
                                    + plain(nullToZero(mold.getLifeReleaseQty())),
                            SYSTEM_OPERATOR);
                    locked++;
                }
            }
            catch (Exception e)
            {
                log.error("寿命预警刷新失败 moldId={} moldCode={}", mold.getId(), mold.getMoldCode(), e);
            }
        }
        return new WarningRefreshResult(scanned, levelUpdated, locked);
    }

    /** 调整后的寿命列回写：remaining_life 允许为负（超出的量），口径与下模结算一致 */
    private void updateCurrentLife(Mold mold, BigDecimal currentLife, String operator)
    {
        BigDecimal designLife = mold.getDesignLife();
        BigDecimal lifeRate = MoldLifeLevels.rate(currentLife, designLife);
        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, mold.getId())
                .set(Mold::getCurrentLife, currentLife)
                .set(Mold::getRemainingLife, nullToZero(designLife).subtract(currentLife))
                .set(Mold::getLifeRate, lifeRate)
                .set(Mold::getLifeWarningLevel,
                        MoldLifeLevels.resolve(findTypeConfig(mold.getTypeCode()), lifeRate))
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        if (moldMapper.update(null, update) <= 0)
        {
            throw new ServiceException("模具不存在或已删除：" + mold.getId());
        }
    }

    /** 预警任务只刷等级/比例；等级未变时不产生任何写入 */
    private void updateWarningLevel(Long moldId, BigDecimal lifeRate, String level)
    {
        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, moldId)
                .set(Mold::getLifeRate, lifeRate)
                .set(Mold::getLifeWarningLevel, level)
                .set(Mold::getUpdateBy, SYSTEM_OPERATOR)
                .set(Mold::getGmtModified, new Date());
        moldMapper.update(null, update);
    }

    /**
     * 非状态迁移的操作留痕（design §10.2）：before/after 写当前状态，
     * change_reason 记录业务前后值与原因，source_type=MANUAL。
     */
    private void writeStatusLog(Mold mold, String reason, String operator)
    {
        MoldStatusLog statusLog = new MoldStatusLog();
        statusLog.setMoldId(mold.getId());
        statusLog.setBeforeStatus(mold.getStatus());
        statusLog.setAfterStatus(mold.getStatus());
        statusLog.setSourceType(SOURCE_MANUAL);
        statusLog.setChangeReason(reason);
        statusLog.setOperatorId(currentUserIdQuietly());
        statusLog.setCreateBy(operator);
        statusLog.setCreateTime(new Date());
        moldStatusLogMapper.insert(statusLog);
    }

    /** 台账转 VO：行内补模具编号/名称快照，前端不渲染雪花 ID */
    private static MoldLifeRecordVO toRecordVo(MoldLifeRecord record, Map<Long, Mold> molds)
    {
        MoldLifeRecordVO vo = new MoldLifeRecordVO();
        BeanUtils.copyProperties(record, vo);
        Mold mold = record.getMoldId() == null ? null : molds.get(record.getMoldId());
        if (mold != null)
        {
            vo.setMoldCode(mold.getMoldCode());
            vo.setMoldName(mold.getMoldName());
        }
        return vo;
    }

    /** 批量带出本页模具编号/名称，避免逐行查主档 */
    private Map<Long, Mold> loadMoldBrief(List<MoldLifeRecord> records)
    {
        List<Long> moldIds = records.stream()
                .map(MoldLifeRecord::getMoldId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (moldIds.isEmpty())
        {
            return Map.of();
        }
        return moldMapper.selectBatchIds(moldIds).stream()
                .collect(Collectors.toMap(Mold::getId, Function.identity(), (left, right) -> left));
    }

    private Map<String, MoldTypeConfig> loadTypeConfigs()
    {
        return moldTypeConfigService.selectTypeList().stream()
                .filter(config -> config.getTypeCode() != null)
                .collect(Collectors.toMap(MoldTypeConfig::getTypeCode, Function.identity(),
                        (left, right) -> left));
    }

    private MoldTypeConfig findTypeConfig(String typeCode)
    {
        if (typeCode == null)
        {
            return null;
        }
        for (MoldTypeConfig config : moldTypeConfigService.selectTypeList())
        {
            if (typeCode.equals(config.getTypeCode()))
            {
                return config;
            }
        }
        return null;
    }

    private Mold requireMoldForUpdate(Long id)
    {
        Mold mold = id == null ? null : moldMapper.selectByIdForUpdate(id);
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + id);
        }
        return mold;
    }

    /** 日期参数解析：空返回 null，非法格式直接拒绝，避免静默忽略筛选条件 */
    private static LocalDate parseDay(String value, String label)
    {
        try
        {
            return LocalDate.parse(value.trim());
        }
        catch (Exception e)
        {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd：" + value);
        }
    }

    /** 是否已达寿命上限：current_life ≥ design_life + life_release_qty */
    private static boolean overrun(BigDecimal currentLife, BigDecimal designLife, BigDecimal releaseQty)
    {
        return currentLife.compareTo(designLife.add(nullToZero(releaseQty))) >= 0;
    }

    private static BigDecimal nullToZero(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 日志/提示中的数量展示：去掉无意义的尾随 0 */
    private static String plain(BigDecimal value)
    {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    /**
     * 操作人ID：定时任务/系统调用没有登录上下文，取不到时留空，不影响主业务。
     */
    private static Long currentUserIdQuietly()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户ID失败，模具寿命操作人ID按空值继续", e);
            return null;
        }
    }
}
