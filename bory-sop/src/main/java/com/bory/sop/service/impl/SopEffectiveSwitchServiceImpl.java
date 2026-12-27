package com.bory.sop.service.impl;

import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.event.BoryDomainEventBus;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopReadAck;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.domain.event.SopVersionLifecycleEvent;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopReadAckMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopEffectiveSwitchService;
import com.bory.sop.support.SopConstants;

/**
 * T2 到期切换 + T3 签收过期消费实现（§6.2/§6.3）。
 * <p>幂等口径：所有状态迁移 SQL 自带源状态守卫（重复执行为 0 行空操作）；
 * 每行迁移前对 sop_master 行锁，与 T1 发布互斥；单轮上限防长事务。</p>
 */
@Service
public class SopEffectiveSwitchServiceImpl implements ISopEffectiveSwitchService
{
    @Autowired
    private SopVersionMapper versionMapper;

    @Autowired
    private SopMasterMapper masterMapper;

    @Autowired
    private SopReadAckMapper ackMapper;

    @Autowired
    private BoryDomainEventBus eventBus;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int switchDueScheduled()
    {
        Date now = new Date();
        List<SopVersion> due = versionMapper.selectDueScheduled(now, SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE);
        int switched = 0;
        for (SopVersion candidate : due)
        {
            // 与 T1 同锚点：行锁主档后再迁移
            masterMapper.selectForUpdate(candidate.getSopId());
            // 顶替原 EFFECTIVE（同 T1 步骤 8 语义，expire 截断到新生效时刻）
            versionMapper.supersedeOnPublish(candidate.getSopId(), candidate.getId(),
                    candidate.getEffectiveTime());
            int rows = versionMapper.promoteScheduled(candidate.getId(), now);
            if (rows > 0)
            {
                masterMapper.updateEffectivePointer(candidate.getSopId(), candidate.getId());
                eventBus.publishEvent(new SopVersionLifecycleEvent(SopConstants.EVENT_VERSION_PUBLISHED,
                        candidate.getSopId(), candidate.getId(), null, now));
                switched++;
            }
        }
        return switched;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireNaturalVersions()
    {
        Date now = new Date();
        List<SopVersion> expired = versionMapper.selectNaturalExpired(now, SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE);
        int count = 0;
        for (SopVersion candidate : expired)
        {
            masterMapper.selectForUpdate(candidate.getSopId());
            int rows = versionMapper.markNaturalExpired(candidate.getId(), now);
            if (rows > 0)
            {
                SopMaster master = masterMapper.selectById(candidate.getSopId());
                if (master != null && candidate.getId().equals(master.getCurrentEffectiveVersionId()))
                {
                    masterMapper.updateEffectivePointer(master.getId(), null);
                }
                count++;
            }
        }
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int consumeAckExpire(Long versionId, String reason)
    {
        Date now = new Date();
        int total = 0;
        // LIMIT 500 分批直到不足一批（G08：异步消费，绝不进发布事务）
        while (true)
        {
            int rows = ackMapper.expireBatch(versionId, reason, now, SopConstants.ACK_EXPIRE_BATCH_SIZE);
            total += rows;
            if (rows < SopConstants.ACK_EXPIRE_BATCH_SIZE)
            {
                break;
            }
        }
        return total;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int sweepStaleAcks()
    {
        List<Long> versionIds = ackMapper.selectVersionsNeedingAckExpire(SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE);
        int swept = 0;
        for (Long versionId : versionIds)
        {
            SopVersion version = versionMapper.selectById(versionId);
            if (version == null)
            {
                continue;
            }
            String reason = switch (SopVersionStatus.valueOf(version.getVersionStatus()))
            {
                case SUSPENDED -> SopConstants.ACK_EXPIRE_SUSPENDED;
                case RETIRED -> SopConstants.ACK_EXPIRE_RETIRED;
                case SUPERSEDED -> SopConstants.ACK_EXPIRE_SUPERSEDED;
                default -> null;
            };
            if (reason == null)
            {
                continue;
            }
            consumeAckExpire(versionId, reason);
            swept++;
        }
        return swept;
    }

    /** 指定员工在指定版本上的有效签收行（读取/签收服务共用口径）。 */
    SopReadAck findAck(Long employeeId, Long versionId)
    {
        return ackMapper.selectOne(Wrappers.<SopReadAck>lambdaQuery()
                .eq(SopReadAck::getEmployeeId, employeeId)
                .eq(SopReadAck::getSopVersionId, versionId), false);
    }
}
