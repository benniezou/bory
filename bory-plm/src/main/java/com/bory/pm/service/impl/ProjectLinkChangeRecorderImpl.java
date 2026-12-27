package com.bory.pm.service.impl;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.pm.domain.BusProjectLinkChange;
import com.bory.pm.mapper.BusProjectLinkChangeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * {@link ProjectLinkChangeRecorder} 的 PLM 侧适配：bus_project_link_change 唯一写入出口。
 * <p>
 * 只追加不修改；与调用方业务更新同事务（REQUIRED），主流程回滚则留痕一起回滚，
 * 保证「有变更必有留痕」。服务端时间与雪花ID由本实现统一落列，操作人语义
 * （operator_id/operator_name）按业务口径写入，不复用审计列。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class ProjectLinkChangeRecorderImpl implements ProjectLinkChangeRecorder
{
    @Autowired
    private BusProjectLinkChangeMapper linkChangeMapper;

    @Override
    public void record(LinkChange change)
    {
        if (change == null || change.getBizId() == null)
        {
            throw new ServiceException("关联留痕缺少业务主单，拒绝落行");
        }
        if (!StringUtils.hasText(change.getBizType()) || !StringUtils.hasText(change.getChangeType()))
        {
            throw new ServiceException("关联留痕缺少业务域或变更类型，拒绝落行");
        }
        if (!StringUtils.hasText(change.getChangeReason()))
        {
            throw new ServiceException("关联留痕原因必填（准入矩阵要求），拒绝落行");
        }
        if (CHANGE_BIND.equals(change.getChangeType()) && change.getNewProjectId() == null)
        {
            throw new ServiceException("BIND 留痕必须携带新项目ID");
        }
        if (CHANGE_UNBIND.equals(change.getChangeType()) && change.getOldProjectId() == null)
        {
            throw new ServiceException("UNBIND 留痕必须携带原项目ID");
        }
        if (CHANGE_REBIND.equals(change.getChangeType())
                && (change.getOldProjectId() == null || change.getNewProjectId() == null))
        {
            throw new ServiceException("REBIND 留痕必须同时携带新旧项目ID");
        }
        BusProjectLinkChange row = new BusProjectLinkChange();
        row.setId(IdWorker.getId());
        row.setBizType(change.getBizType());
        row.setBizId(change.getBizId());
        row.setBizNo(change.getBizNo());
        row.setOldProjectId(change.getOldProjectId());
        row.setNewProjectId(change.getNewProjectId());
        row.setChangeType(change.getChangeType());
        row.setChangeReason(change.getChangeReason());
        row.setOperatorId(change.getOperatorId() == null ? 0L : change.getOperatorId());
        row.setOperatorName(StringUtils.hasText(change.getOperatorName()) ? change.getOperatorName() : "system");
        row.setChangeTime(LocalDateTime.now());
        row.setSource(StringUtils.hasText(change.getSource()) ? change.getSource() : SOURCE_MANUAL);
        row.setApprovalNo(change.getApprovalNo());
        row.setExtPayload(change.getExtPayload());
        linkChangeMapper.insert(row);
    }
}
