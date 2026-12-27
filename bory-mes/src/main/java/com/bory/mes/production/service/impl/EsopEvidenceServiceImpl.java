package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.mes.production.domain.MesEsopEvidence;
import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopMatchItem;
import com.bory.mes.production.domain.dto.EsopEvidenceRegisterDTO;
import com.bory.mes.production.mapper.MesEsopEvidenceMapper;
import com.bory.mes.production.mapper.MesEsopExecutionMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemMapper;
import com.bory.mes.production.service.IEsopEvidenceService;
import com.bory.mes.production.service.esop.EsopConstants;

/**
 * ESOP 证据实现（五要素采集 + DMS file_id 引用绑定）。
 * <p>
 * 绑定闭环（A03-30/FE-G45）：登记与文件引用校验同一事务——fileId 在 sys_file 不存在/跨域空引用
 * → bind_status=FAILED 提示重采，绝不遗留"看似已绑定"的假闭环；作废为追加式状态位，不物理删除。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class EsopEvidenceServiceImpl implements IEsopEvidenceService
{
    private static final Set<String> SOURCES = Set.of("SITE_PHOTO", "CHECK_IMAGE", "MEASURE_REPORT", "VIDEO");
    private static final Set<String> REVIEWS = Set.of(EsopConstants.EVIDENCE_REVIEW_PENDING,
            EsopConstants.EVIDENCE_REVIEW_CONFIRMED, EsopConstants.EVIDENCE_REVIEW_REJECTED);

    private final MesEsopEvidenceMapper evidenceMapper;
    private final MesEsopExecutionMapper executionMapper;
    private final MesEsopMatchItemMapper matchItemMapper;
    private final SysFileMapper sysFileMapper;

    public EsopEvidenceServiceImpl(MesEsopEvidenceMapper evidenceMapper,
            MesEsopExecutionMapper executionMapper,
            MesEsopMatchItemMapper matchItemMapper,
            SysFileMapper sysFileMapper)
    {
        this.evidenceMapper = evidenceMapper;
        this.executionMapper = executionMapper;
        this.matchItemMapper = matchItemMapper;
        this.sysFileMapper = sysFileMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long register(EsopEvidenceRegisterDTO dto)
    {
        if (dto == null || dto.getExecutionId() == null)
        {
            throw new ServiceException("证据登记必须挂接执行");
        }
        if (dto.getTakenAt() == null)
        {
            throw new ServiceException("采集时刻 taken_at 必填（五要素之一，区别于上传时刻）");
        }
        if (!SOURCES.contains(dto.getEvidenceSource()))
        {
            throw new ServiceException("非法证据来源: " + dto.getEvidenceSource());
        }
        MesEsopExecution execution = executionMapper.selectById(dto.getExecutionId());
        if (execution == null)
        {
            throw new ServiceException("执行不存在: " + dto.getExecutionId());
        }
        MesEsopEvidence evidence = new MesEsopEvidence();
        evidence.setExecutionId(execution.getId());
        evidence.setExecutionStepId(dto.getExecutionStepId());
        evidence.setEmployeeId(execution.getEmployeeId());
        evidence.setSopVersionId(execution.getSopVersionId());
        evidence.setOperationSeq(execution.getOperationSeq());
        MesEsopMatchItem item = execution.getMatchItemId() == null ? null
                : matchItemMapper.selectById(execution.getMatchItemId());
        if (item != null)
        {
            evidence.setMatchItemId(item.getId());
        }
        evidence.setFileId(dto.getFileId());
        evidence.setFileVersionId(dto.getFileVersionId());
        evidence.setFileHash(dto.getFileHash());
        evidence.setTakenAt(dto.getTakenAt());
        evidence.setUploadedBy(currentUserId());
        evidence.setUploadedAt(LocalDateTime.now());
        evidence.setEvidenceSource(dto.getEvidenceSource());
        evidence.setReviewStatus(EsopConstants.EVIDENCE_REVIEW_PENDING);
        evidence.setVoidedFlag(0);
        evidence.setDescription(dto.getDescription());
        // 绑定闭环：文件引用即刻校验（缺失/查不到 → FAILED，提示重采）
        boolean bound = dto.getFileId() != null && sysFileMapper.selectById(dto.getFileId()) != null;
        evidence.setBindStatus(bound ? EsopConstants.EVIDENCE_BIND_BOUND : EsopConstants.EVIDENCE_BIND_FAILED);
        if (!bound)
        {
            evidence.setRemark("文件引用未闭环（fileId 缺失或 DMS 查无），请重采/重传后重新登记");
        }
        evidenceMapper.insert(evidence);
        return evidence.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int review(Long evidenceId, String reviewStatus, String comment)
    {
        MesEsopEvidence evidence = require(evidenceId);
        if (!REVIEWS.contains(reviewStatus))
        {
            throw new ServiceException("非法复核状态: " + reviewStatus);
        }
        if (EsopConstants.EVIDENCE_REVIEW_PENDING.equals(reviewStatus))
        {
            throw new ServiceException("复核结果只允许 CONFIRMED/REJECTED");
        }
        if (!EsopConstants.EVIDENCE_REVIEW_PENDING.equals(evidence.getReviewStatus()))
        {
            throw new ServiceException("证据已复核（当前 " + evidence.getReviewStatus() + "），不可重复复核");
        }
        MesEsopEvidence upd = new MesEsopEvidence();
        upd.setId(evidenceId);
        upd.setVersion(evidence.getVersion());
        upd.setReviewStatus(reviewStatus);
        upd.setRemark(comment);
        return evidenceMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int voidEvidence(Long evidenceId, String reason)
    {
        MesEsopEvidence evidence = require(evidenceId);
        if (intToBool(evidence.getVoidedFlag()))
        {
            throw new ServiceException("证据已作废");
        }
        if (isBlank(reason))
        {
            throw new ServiceException("作废必须填写理由");
        }
        MesEsopEvidence upd = new MesEsopEvidence();
        upd.setId(evidenceId);
        upd.setVersion(evidence.getVersion());
        upd.setVoidedFlag(1);
        upd.setVoidedBy(currentUserId());
        upd.setVoidedTime(LocalDateTime.now());
        upd.setVoidReason(reason);
        return evidenceMapper.updateById(upd);
    }

    @Override
    public List<MesEsopEvidence> listByExecution(Long executionId)
    {
        return evidenceMapper.selectList(new LambdaQueryWrapper<MesEsopEvidence>()
                .eq(MesEsopEvidence::getExecutionId, executionId)
                .orderByDesc(MesEsopEvidence::getId));
    }

    @Override
    public List<MesEsopEvidence> selectList(MesEsopEvidence query)
    {
        LambdaQueryWrapper<MesEsopEvidence> w = new LambdaQueryWrapper<>();
        if (query != null)
        {
            w.eq(query.getExecutionId() != null, MesEsopEvidence::getExecutionId, query.getExecutionId());
            w.eq(query.getExecutionStepId() != null, MesEsopEvidence::getExecutionStepId, query.getExecutionStepId());
            w.eq(query.getEmployeeId() != null, MesEsopEvidence::getEmployeeId, query.getEmployeeId());
            w.eq(!isBlank(query.getReviewStatus()), MesEsopEvidence::getReviewStatus, query.getReviewStatus());
            w.eq(!isBlank(query.getBindStatus()), MesEsopEvidence::getBindStatus, query.getBindStatus());
        }
        w.orderByDesc(MesEsopEvidence::getId);
        return evidenceMapper.selectList(w);
    }

    @Override
    public MesEsopEvidence selectById(Long id)
    {
        return evidenceMapper.selectById(id);
    }

    private MesEsopEvidence require(Long id)
    {
        MesEsopEvidence evidence = id == null ? null : evidenceMapper.selectById(id);
        if (evidence == null)
        {
            throw new ServiceException("证据不存在: " + id);
        }
        return evidence;
    }

    private static Long currentUserId()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (RuntimeException e)
        {
            return null;
        }
    }

    private static boolean intToBool(Integer v)
    {
        return v != null && v != 0;
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
