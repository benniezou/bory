package com.bory.sop.service.impl;

import java.text.SimpleDateFormat;
import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.support.BusinessNumberGenerator;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.sop.domain.SopPrintIssue;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopPrintIssueRequest;
import com.bory.sop.domain.dto.SopPrintRecoverRequest;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.mapper.SopPrintIssueMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopPrintService;
import com.bory.sop.support.SopConstants;

/**
 * 受控打印服务实现（§3.1.14）：打印批次（print_no，编码中心）+ 份号（copy_no）逐份台账；
 * 领用即带水印（批次/份号/领用人/时间，默认口径）；回收/遗失仅允许 ISSUED 行，追加留痕不改内容列。
 */
@Service
public class SopPrintServiceImpl implements ISopPrintService
{
    @Autowired
    private SopPrintIssueMapper printMapper;

    @Autowired
    private SopVersionMapper versionMapper;

    @Autowired
    private BusinessNumberGenerator numberGenerator;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long issue(SopPrintIssueRequest request, Long operatorId)
    {
        if (request == null || request.getVersionId() == null)
        {
            throw new ServiceException("versionId 必填");
        }
        if (request.getIssuedTo() == null)
        {
            throw new ServiceException("领用人必填（受控文件责任到人）");
        }
        if (request.getCopyNo() == null || request.getCopyNo().isBlank())
        {
            throw new ServiceException("份号必填（uk print_no+copy_no 逐份台账）");
        }
        SopVersion version = versionMapper.selectById(request.getVersionId());
        if (version == null)
        {
            throw new ServiceException("SOP 版本不存在: " + request.getVersionId());
        }
        if (!SopVersionStatus.EFFECTIVE.name().equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅当前生效版本可受控打印，当前状态: " + version.getVersionStatus());
        }
        Date now = new Date();
        SopPrintIssue issue = new SopPrintIssue();
        issue.setPrintNo(numberGenerator.next(SopConstants.NUMBER_SOP_PRINT, version.getSopId()));
        issue.setSopVersionId(version.getId());
        issue.setCopyNo(request.getCopyNo().trim());
        issue.setIssuedTo(request.getIssuedTo());
        issue.setIssuedAt(now);
        issue.setIssuedBy(operatorId);
        issue.setRecoverStatus(SopConstants.PRINT_ISSUED);
        issue.setPrintJobId(request.getPrintJobId());
        issue.setWatermarkText(buildWatermark(request.getWatermarkText(), issue));
        printMapper.insert(issue);
        return issue.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recover(Long id, SopPrintRecoverRequest request, Long operatorId)
    {
        SopPrintIssue current = printMapper.selectById(id);
        if (current == null)
        {
            throw new ServiceException("打印台账不存在: " + id);
        }
        if (!SopConstants.PRINT_ISSUED.equals(current.getRecoverStatus()))
        {
            throw new ServiceException("仅领用中（ISSUED）的份可回收/遗失，当前状态: "
                    + current.getRecoverStatus());
        }
        boolean lost = request != null && Boolean.TRUE.equals(request.getMarkLost());
        if (lost && (request.getReason() == null || request.getReason().isBlank()))
        {
            throw new ServiceException("遗失必须填写原因");
        }
        SopPrintIssue patch = new SopPrintIssue();
        patch.setId(id);
        patch.setRecoverStatus(lost ? SopConstants.PRINT_LOST : SopConstants.PRINT_RECOVERED);
        patch.setRecoveredBy(operatorId);
        patch.setRecoveredAt(new Date());
        patch.setVersion(current.getVersion());
        if (lost)
        {
            patch.setRemark("遗失: " + request.getReason());
        }
        OptimisticLockUtils.checkUpdated(printMapper.updateById(patch), "打印台账回收");
    }

    @Override
    public IPage<SopPrintIssue> page(SopPrintIssue query, int pageNum, int pageSize)
    {
        Page<SopPrintIssue> page = new Page<>(Math.max(pageNum, 1),
                Math.min(Math.max(pageSize, 1), SopConstants.MAX_PAGE_SIZE));
        return printMapper.selectPage(page, Wrappers.<SopPrintIssue>lambdaQuery()
                .eq(query.getSopVersionId() != null, SopPrintIssue::getSopVersionId, query.getSopVersionId())
                .eq(query.getPrintNo() != null && !query.getPrintNo().isBlank(),
                        SopPrintIssue::getPrintNo, query.getPrintNo())
                .eq(query.getIssuedTo() != null, SopPrintIssue::getIssuedTo, query.getIssuedTo())
                .eq(query.getRecoverStatus() != null && !query.getRecoverStatus().isBlank(),
                        SopPrintIssue::getRecoverStatus, query.getRecoverStatus())
                .orderByDesc(SopPrintIssue::getIssuedAt));
    }

    /** 默认水印：批次 份号 领用人 时间；调用方显式提供则原样使用（审计仍认台账字段）。 */
    private String buildWatermark(String custom, SopPrintIssue issue)
    {
        if (custom != null && !custom.isBlank())
        {
            return custom.trim();
        }
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm").format(issue.getIssuedAt());
        return issue.getPrintNo() + " " + issue.getCopyNo() + " 领用人:" + issue.getIssuedTo() + " " + time;
    }
}
