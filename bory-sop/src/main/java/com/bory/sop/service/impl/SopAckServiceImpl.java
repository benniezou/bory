package com.bory.sop.service.impl;

import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.sop.domain.SopReadAck;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.mapper.SopReadAckMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopAckService;
import com.bory.sop.support.SopConstants;

/**
 * 签收服务实现（§3.1.12）：uk(employee_id, sop_version_id) 单人单版一行。
 * <p>EXPIRED 行拒绝直接确认（签收已过期，须针对当前有效版本重新签收）；
 * ACKED 重复提交幂等返回；PENDING/缺行 → ACKED。身份 W04：employeeId 服务端注入。</p>
 */
@Service
public class SopAckServiceImpl implements ISopAckService
{
    @Autowired
    private SopReadAckMapper ackMapper;

    @Autowired
    private SopVersionMapper versionMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long ack(Long versionId, String channel, Long employeeId)
    {
        if (employeeId == null)
        {
            throw new ServiceException("缺少服务端登录身份，拒绝签收");
        }
        SopVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("SOP 版本不存在: " + versionId);
        }
        if (!SopVersionStatus.EFFECTIVE.name().equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅当前生效版本可签收，当前状态: " + version.getVersionStatus());
        }
        SopReadAck existing = ackMapper.selectOne(Wrappers.<SopReadAck>lambdaQuery()
                .eq(SopReadAck::getEmployeeId, employeeId)
                .eq(SopReadAck::getSopVersionId, versionId), false);
        Date now = new Date();
        if (existing == null)
        {
            SopReadAck ack = new SopReadAck();
            ack.setId(IdWorker.getId());
            ack.setEmployeeId(employeeId);
            ack.setSopId(version.getSopId());
            ack.setSopVersionId(versionId);
            ack.setAckStatus(SopConstants.ACK_ACKED);
            ack.setAckedTime(now);
            ack.setChannel(channel);
            ackMapper.insert(ack);
            return ack.getId();
        }
        if (SopConstants.ACK_EXPIRED.equals(existing.getAckStatus()))
        {
            throw new ServiceException("签收已过期（" + existing.getExpireReason()
                    + "），请针对当前有效版本重新签收");
        }
        if (SopConstants.ACK_ACKED.equals(existing.getAckStatus()))
        {
            return existing.getId();
        }
        SopReadAck patch = new SopReadAck();
        patch.setId(existing.getId());
        patch.setAckStatus(SopConstants.ACK_ACKED);
        patch.setAckedTime(now);
        patch.setChannel(channel);
        patch.setVersion(existing.getVersion());
        OptimisticLockUtils.checkUpdated(ackMapper.updateById(patch), "SOP 签收确认");
        return existing.getId();
    }

    @Override
    public IPage<SopReadAck> page(SopReadAck query, int pageNum, int pageSize)
    {
        Page<SopReadAck> page = new Page<>(Math.max(pageNum, 1),
                Math.min(Math.max(pageSize, 1), SopConstants.MAX_PAGE_SIZE));
        return ackMapper.selectPage(page, Wrappers.<SopReadAck>lambdaQuery()
                .eq(query.getEmployeeId() != null, SopReadAck::getEmployeeId, query.getEmployeeId())
                .eq(query.getSopId() != null, SopReadAck::getSopId, query.getSopId())
                .eq(query.getSopVersionId() != null, SopReadAck::getSopVersionId, query.getSopVersionId())
                .eq(query.getAckStatus() != null && !query.getAckStatus().isBlank(),
                        SopReadAck::getAckStatus, query.getAckStatus())
                .orderByDesc(SopReadAck::getId));
    }
}
