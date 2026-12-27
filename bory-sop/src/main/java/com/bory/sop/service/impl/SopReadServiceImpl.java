package com.bory.sop.service.impl;

import java.time.LocalDate;
import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.sop.domain.SopReadAck;
import com.bory.sop.domain.SopReadRecord;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopViewRequest;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.mapper.SopReadAckMapper;
import com.bory.sop.mapper.SopReadRecordMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopReadService;
import com.bory.sop.support.SopConstants;

/**
 * 阅读记录服务实现（§3.1.11）：日聚合 UPSERT（焦点切换≠签收、不逐次写明细）。
 * 身份口径 W04：employeeId 一律由服务端登录态注入（Controller 传入），请求体自报身份无效。
 * 首次阅读当前有效版本时登记 PENDING 签收行（签收是独立动作，两者分离）。
 */
@Service
public class SopReadServiceImpl implements ISopReadService
{
    @Autowired
    private SopReadRecordMapper readRecordMapper;

    @Autowired
    private SopReadAckMapper ackMapper;

    @Autowired
    private SopVersionMapper versionMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long recordView(SopViewRequest request, Long employeeId)
    {
        if (employeeId == null)
        {
            throw new ServiceException("缺少服务端登录身份，拒绝记录阅读");
        }
        if (request == null || request.getVersionId() == null)
        {
            throw new ServiceException("versionId 必填");
        }
        SopVersion version = versionMapper.selectById(request.getVersionId());
        if (version == null)
        {
            throw new ServiceException("SOP 版本不存在: " + request.getVersionId());
        }
        if (!SopVersionStatus.EFFECTIVE.name().equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅当前生效版本记录阅读，当前状态: " + version.getVersionStatus());
        }
        Date now = new Date();
        LocalDate today = LocalDate.now();
        // uk(employee_id, sop_version_id, read_date)：先查当日行以回传稳定聚合行 ID
        SopReadRecord dayRow = readRecordMapper.selectOne(Wrappers.<SopReadRecord>lambdaQuery()
                .eq(SopReadRecord::getEmployeeId, employeeId)
                .eq(SopReadRecord::getSopVersionId, version.getId())
                .eq(SopReadRecord::getReadDate, today), false);
        SopReadRecord record = new SopReadRecord();
        record.setId(dayRow != null ? dayRow.getId() : IdWorker.getId());
        record.setEmployeeId(employeeId);
        record.setSopId(version.getSopId());
        record.setSopVersionId(version.getId());
        record.setReadDate(today);
        record.setFirstViewAt(now);
        record.setLastViewAt(now);
        record.setViewCount(1);
        record.setChannel(request.getChannel());
        record.setWorkstationSiteId(request.getWorkstationSiteId());
        record.setMoId(request.getMoId());
        record.setOperationSeq(request.getOperationSeq());
        record.setCreateBy(String.valueOf(employeeId));
        record.setUpdateBy(String.valueOf(employeeId));
        record.setGmtCreate(now);
        record.setGmtModified(now);
        readRecordMapper.upsertDaily(record);

        ensurePendingAck(employeeId, version, now);
        return record.getId();
    }

    @Override
    public IPage<SopReadRecord> page(SopReadRecord query, int pageNum, int pageSize)
    {
        Page<SopReadRecord> page = new Page<>(Math.max(pageNum, 1),
                Math.min(Math.max(pageSize, 1), SopConstants.MAX_PAGE_SIZE));
        return readRecordMapper.selectPage(page, Wrappers.<SopReadRecord>lambdaQuery()
                .eq(query.getEmployeeId() != null, SopReadRecord::getEmployeeId, query.getEmployeeId())
                .eq(query.getSopId() != null, SopReadRecord::getSopId, query.getSopId())
                .eq(query.getSopVersionId() != null, SopReadRecord::getSopVersionId, query.getSopVersionId())
                .eq(query.getReadDate() != null, SopReadRecord::getReadDate, query.getReadDate())
                .orderByDesc(SopReadRecord::getLastViewAt));
    }

    private void ensurePendingAck(Long employeeId, SopVersion version, Date now)
    {
        Long exists = ackMapper.selectCount(Wrappers.<SopReadAck>lambdaQuery()
                .eq(SopReadAck::getEmployeeId, employeeId)
                .eq(SopReadAck::getSopVersionId, version.getId()));
        if (exists != null && exists > 0)
        {
            return;
        }
        SopReadAck ack = new SopReadAck();
        ack.setId(IdWorker.getId());
        ack.setEmployeeId(employeeId);
        ack.setSopId(version.getSopId());
        ack.setSopVersionId(version.getId());
        ack.setAckStatus(SopConstants.ACK_PENDING);
        ackMapper.insert(ack);
    }
}
