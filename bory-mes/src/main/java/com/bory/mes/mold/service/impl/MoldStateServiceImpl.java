package com.bory.mes.mold.service.impl;

import java.util.Date;
import java.util.Map;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.mes.mold.domain.Mold;
import com.bory.mes.mold.domain.MoldStatusLog;
import com.bory.mes.mold.enums.MoldStatusEnum;
import com.bory.mes.mold.mapper.MoldMapper;
import com.bory.mes.mold.mapper.MoldStatusLogMapper;
import com.bory.mes.mold.service.IMoldStateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模具状态机实现（design §4.3 / §6.3）
 * <p>
 * 唯一的状态写入口：事务内先锁 mold 行，校验硬编码迁移表，再 CAS 更新
 * （where id=? and status=?），rows=0 视为并发冲突；变更成功后同事务写
 * mold_status_log。目标状态与当前状态相同时视为幂等，不写日志。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldStateServiceImpl implements IMoldStateService
{
    private static final Logger log = LoggerFactory.getLogger(MoldStateServiceImpl.class);

    /**
     * 合法迁移表（design §4.3）：key=当前状态，value=允许迁往的目标状态。
     * <ul>
     *   <li>DRAFT：提交验收 / 报废</li>
     *   <li>PENDING_ACCEPTANCE：验收通过 / 报废</li>
     *   <li>AVAILABLE：上模 / 保养开始 / 报修 / 锁定 / 报废</li>
     *   <li>IN_USE：下模（可用或锁定）；IN_USE 禁止保养、报废、删除</li>
     *   <li>MAINTENANCE：保养验收通过 / 报废</li>
     *   <li>REPAIRING：维修验收通过（可用或锁定）/ 报废</li>
     *   <li>LOCKED：超寿命放行 / 报废</li>
     *   <li>SCRAPPED：不可逆</li>
     * </ul>
     */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            MoldStatusEnum.DRAFT.name(),
            Set.of(MoldStatusEnum.PENDING_ACCEPTANCE.name(), MoldStatusEnum.SCRAPPED.name()),
            MoldStatusEnum.PENDING_ACCEPTANCE.name(),
            Set.of(MoldStatusEnum.AVAILABLE.name(), MoldStatusEnum.SCRAPPED.name()),
            MoldStatusEnum.AVAILABLE.name(),
            Set.of(MoldStatusEnum.IN_USE.name(), MoldStatusEnum.MAINTENANCE.name(),
                    MoldStatusEnum.REPAIRING.name(), MoldStatusEnum.LOCKED.name(),
                    MoldStatusEnum.SCRAPPED.name()),
            MoldStatusEnum.IN_USE.name(),
            Set.of(MoldStatusEnum.AVAILABLE.name(), MoldStatusEnum.LOCKED.name()),
            MoldStatusEnum.MAINTENANCE.name(),
            Set.of(MoldStatusEnum.AVAILABLE.name(), MoldStatusEnum.SCRAPPED.name()),
            MoldStatusEnum.REPAIRING.name(),
            Set.of(MoldStatusEnum.AVAILABLE.name(), MoldStatusEnum.LOCKED.name(),
                    MoldStatusEnum.SCRAPPED.name()),
            MoldStatusEnum.LOCKED.name(),
            Set.of(MoldStatusEnum.AVAILABLE.name(), MoldStatusEnum.SCRAPPED.name()),
            MoldStatusEnum.SCRAPPED.name(),
            Set.of());

    /** 默认来源：档案页手工操作 */
    private static final String DEFAULT_SOURCE_TYPE = "MANUAL";

    @Autowired
    private MoldMapper moldMapper;

    @Autowired
    private MoldStatusLogMapper moldStatusLogMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long moldId, String target, String sourceType, Long sourceId, String reason,
            String operator)
    {
        if (moldId == null)
        {
            throw new ServiceException("模具ID不能为空");
        }
        if (StringUtils.isEmpty(target) || !MoldStatusEnum.isKnown(target))
        {
            throw new ServiceException("未知的模具状态：" + target);
        }

        // 行锁只在事务内（§6.1）：锁内读取当前状态，迁移校验与 CAS 都基于这一快照
        Mold mold = moldMapper.selectByIdForUpdate(moldId);
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + moldId);
        }

        String from = mold.getStatus();
        if (target.equals(from))
        {
            // 幂等：调用方可能重复提交，状态没变就不写日志也不做 CAS
            return;
        }
        Set<String> allowed = TRANSITIONS.getOrDefault(from, Set.of());
        if (!allowed.contains(target))
        {
            throw new ServiceException("非法状态迁移：" + MoldStatusEnum.labelOf(from)
                    + " → " + MoldStatusEnum.labelOf(target));
        }

        int rows = moldMapper.updateStatusCas(moldId, from, target, operator);
        if (rows <= 0)
        {
            // 行已被删除或状态在锁外被改动（正常不应发生，CAS 是最后一道闸门）
            throw new ServiceException("模具状态已被其他人变更，请刷新后重试");
        }

        MoldStatusLog log = new MoldStatusLog();
        log.setMoldId(moldId);
        log.setBeforeStatus(from);
        log.setAfterStatus(target);
        log.setSourceType(StringUtils.isEmpty(sourceType) ? DEFAULT_SOURCE_TYPE : sourceType);
        log.setSourceId(sourceId);
        log.setChangeReason(reason);
        log.setOperatorId(currentUserIdQuietly());
        log.setCreateBy(operator);
        log.setCreateTime(new Date());
        moldStatusLogMapper.insert(log);
    }

    /**
     * 状态日志的操作人ID：定时任务/系统调用没有登录上下文，取不到时留空，
     * 不影响主业务；用户名快照仍由调用方传入。
     */
    private static Long currentUserIdQuietly()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户ID失败，模具状态操作人ID按空值继续", e);
            return null;
        }
    }
}
