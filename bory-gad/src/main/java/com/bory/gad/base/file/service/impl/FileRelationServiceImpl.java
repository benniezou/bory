package com.bory.gad.base.file.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.file.constants.FileConstants;
import com.bory.gad.base.file.domain.GadFileRelation;
import com.bory.gad.base.file.dto.FileRelationBindRequest;
import com.bory.gad.base.file.dto.FileRelationItem;
import com.bory.gad.base.file.dto.FileRelationQuery;
import com.bory.gad.base.file.mapper.GadFileRelationMapper;
import com.bory.gad.base.file.service.IFileRelationService;
import com.bory.gad.base.file.vo.FileRelationVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * GAD 公共附件关系编排（批次 01 公共基础表）。
 *
 * <p>绑定：按 (companyId, businessDomain, businessType, businessId, fileId, fileVersion) 唯一校验，
 * 同批重复或库内已存在均拒绝；fileVersion 缺省 1，isCover 缺省 0，新绑定关系状态为 ACTIVE。
 * 解绑：仅 ACTIVE 可解绑，CAS 更新为 INACTIVE 并保留记录；幂等重放校验先于状态校验，保证重试成功返回。
 */
@Service
public class FileRelationServiceImpl implements IFileRelationService {

    private static final String BIZ = FileRelationTxService.BIZ;

    private final FileRelationTxService txService;

    private final GadFileRelationMapper relationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public FileRelationServiceImpl(FileRelationTxService txService, GadFileRelationMapper relationMapper,
                                   IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.relationMapper = relationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<FileRelationVO> page(FileRelationQuery query) {
        FileRelationQuery q = query == null ? new FileRelationQuery() : query;
        Long companyId = requireCompany(q.getCompanyId());
        long pageNum = q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<GadFileRelation> page = new Page<>(pageNum, pageSize);
        IPage<GadFileRelation> source = relationMapper.selectPage(page,
                Wrappers.<GadFileRelation>lambdaQuery()
                        .eq(GadFileRelation::getCompanyId, companyId)
                        .eq(StringUtils.hasText(q.getBusinessDomain()), GadFileRelation::getBusinessDomain,
                                trim(q.getBusinessDomain()))
                        .eq(StringUtils.hasText(q.getBusinessType()), GadFileRelation::getBusinessType,
                                trim(q.getBusinessType()))
                        .eq(q.getBusinessId() != null, GadFileRelation::getBusinessId, q.getBusinessId())
                        .eq(StringUtils.hasText(q.getFileCategory()), GadFileRelation::getFileCategory,
                                trim(q.getFileCategory()))
                        .eq(StringUtils.hasText(q.getRelationStatus()), GadFileRelation::getRelationStatus,
                                trim(q.getRelationStatus()))
                        .orderByDesc(GadFileRelation::getCreatedAt)
                        .orderByDesc(GadFileRelation::getId));
        Page<FileRelationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public FileRelationVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(require(company, id));
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String bind(FileRelationBindRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String businessDomain = ValueFormats.requireText(request.getBusinessDomain(), "业务域", 40);
        String businessType = ValueFormats.requireText(request.getBusinessType(), "业务对象类型", 80);
        Long businessId = ValueFormats.requireId(request.getBusinessId(), "业务对象ID");
        List<FileRelationItem> files = request.getFiles();
        if (files == null || files.isEmpty()) {
            throw new ServiceException("请至少绑定一个文件");
        }
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, FileConstants.ACTION_BIND,
                str(companyId), businessDomain, businessType, str(businessId)));
        for (FileRelationItem item : files) {
            if (item == null) {
                parts.add("");
                continue;
            }
            parts.addAll(Arrays.asList(str(item.getFileId()), trim(item.getFileCategory()),
                    trim(item.getFileName()), trim(item.getFileExtension()), trim(item.getMimeType()),
                    str(item.getFileSize()), str(item.getFileVersion()), str(item.getIsCover())));
        }
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        List<GadFileRelation> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (FileRelationItem item : files) {
            if (item == null) {
                throw new ServiceException("附件项不能为空");
            }
            Long fileId = ValueFormats.requireId(item.getFileId(), "文件ID");
            String fileCategory = ValueFormats.requireText(item.getFileCategory(), "附件分类", 40);
            String fileName = ValueFormats.requireText(item.getFileName(), "文件名称", 255);
            String fileExtension = ValueFormats.trimToNull(item.getFileExtension(), 30, "文件扩展名");
            String mimeType = ValueFormats.trimToNull(item.getMimeType(), 120, "MIME类型");
            if (item.getFileSize() != null && item.getFileSize() < 0L) {
                throw new ServiceException("文件大小不能为负数");
            }
            int fileVersion = item.getFileVersion() == null ? 1 : item.getFileVersion();
            if (fileVersion < 1) {
                throw new ServiceException("附件版本必须大于 0");
            }
            int isCover = item.getIsCover() == null ? 0 : item.getIsCover();
            if (isCover != 0 && isCover != 1) {
                throw new ServiceException("是否封面只能为 0 或 1");
            }
            if (!seen.add(fileId + ":" + fileVersion)) {
                throw new ServiceException("该业务对象已关联相同文件版本：fileId=" + fileId);
            }
            Long exists = relationMapper.selectCount(Wrappers.<GadFileRelation>lambdaQuery()
                    .eq(GadFileRelation::getCompanyId, companyId)
                    .eq(GadFileRelation::getBusinessDomain, businessDomain)
                    .eq(GadFileRelation::getBusinessType, businessType)
                    .eq(GadFileRelation::getBusinessId, businessId)
                    .eq(GadFileRelation::getFileId, fileId)
                    .eq(GadFileRelation::getFileVersion, fileVersion));
            if (exists != null && exists > 0L) {
                throw new ServiceException("该业务对象已关联相同文件版本：fileId=" + fileId);
            }
            GadFileRelation row = new GadFileRelation();
            row.setCompanyId(companyId);
            row.setBusinessDomain(businessDomain);
            row.setBusinessType(businessType);
            row.setBusinessId(businessId);
            row.setFileId(fileId);
            row.setFileCategory(fileCategory);
            row.setFileName(fileName);
            row.setFileExtension(fileExtension);
            row.setMimeType(mimeType);
            row.setFileSize(item.getFileSize());
            row.setFileVersion(fileVersion);
            row.setIsCover(isCover);
            row.setRelationStatus(FileConstants.STATUS_ACTIVE);
            rows.add(row);
        }
        return String.valueOf(txService.bind(companyId, rows, operator, key, fingerprint));
    }

    @Override
    public void unbind(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        GadFileRelation current = require(companyId, id);
        String text = ValueFormats.trimToNull(reason, 500, "解绑原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, FileConstants.ACTION_UNBIND,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (!FileConstants.STATUS_ACTIVE.equals(current.getRelationStatus())) {
            throw new ServiceException("仅有效状态的附件关联可解绑");
        }
        GadFileRelation patch = new GadFileRelation();
        patch.setRelationStatus(FileConstants.STATUS_INACTIVE);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.unbind(companyId, current, patch, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private GadFileRelation require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少附件关联ID");
        }
        GadFileRelation current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("附件关联记录不存在或无权访问");
        }
        return current;
    }

    private FileRelationVO toVO(GadFileRelation relation) {
        FileRelationVO vo = new FileRelationVO();
        vo.setId(ValueFormats.id(relation.getId()));
        vo.setCompanyId(ValueFormats.id(relation.getCompanyId()));
        vo.setBusinessDomain(relation.getBusinessDomain());
        vo.setBusinessType(relation.getBusinessType());
        vo.setBusinessId(ValueFormats.id(relation.getBusinessId()));
        vo.setFileId(ValueFormats.id(relation.getFileId()));
        vo.setFileCategory(relation.getFileCategory());
        vo.setFileName(relation.getFileName());
        vo.setFileExtension(relation.getFileExtension());
        vo.setMimeType(relation.getMimeType());
        vo.setFileSize(relation.getFileSize() == null ? null : String.valueOf(relation.getFileSize()));
        vo.setFileVersion(relation.getFileVersion());
        vo.setIsCover(relation.getIsCover());
        vo.setRelationStatus(relation.getRelationStatus());
        vo.setCreatedBy(ValueFormats.id(relation.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(relation.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(relation.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(relation.getUpdatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
