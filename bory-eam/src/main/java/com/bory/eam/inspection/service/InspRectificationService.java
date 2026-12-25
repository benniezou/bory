package com.bory.eam.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.maintenance.domain.EamMaintTask;
import com.bory.eam.inspection.dto.InspActionRequest;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;

/** 整改闭环：指派、处理、提交、复查、取消与附件，一异常一整改。 */
@Service
public class InspRectificationService {

    private final InspRectificationMapper rectificationMapper;
    private final InspRectificationLogMapper logMapper;
    private final InspRectificationReviewMapper reviewMapper;
    private final InspRectificationFileMapper fileMapper;
    private final InspObjectPort objectPort;
    private final InspSupport support;
    private final BusinessNumberGenerator numberGenerator;

    public InspRectificationService(InspRectificationMapper rectificationMapper,
                                    InspRectificationLogMapper logMapper,
                                    InspRectificationReviewMapper reviewMapper,
                                    InspRectificationFileMapper fileMapper,
                                    InspObjectPort objectPort, InspSupport support,
                                    BusinessNumberGenerator numberGenerator) {
        this.rectificationMapper = rectificationMapper;
        this.logMapper = logMapper;
        this.reviewMapper = reviewMapper;
        this.fileMapper = fileMapper;
        this.objectPort = objectPort;
        this.support = support;
        this.numberGenerator = numberGenerator;
    }

    private OperatorContext operator() {
        return OperatorContext.current();
    }

    private LocalDateTime now() {
        return LocalDateTime.now();
    }

    public IPage<InspRectification> pageRectifications(Integer pageNum, Integer pageSize, String businessDomain,
                                                       String status, String sourceType, String abnormalLevel,
                                                       Long responsibleUserId, String objectType, Long objectId,
                                                       String keyword) {
        return rectificationMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspRectification>lambdaQuery()
                        .eq(StringUtils.hasText(businessDomain), InspRectification::getBusinessDomain, support.upper(businessDomain))
                        .eq(StringUtils.hasText(status), InspRectification::getRectificationStatus, support.upper(status))
                        .eq(StringUtils.hasText(sourceType), InspRectification::getSourceType, support.upper(sourceType))
                        .eq(StringUtils.hasText(abnormalLevel), InspRectification::getAbnormalLevel, support.upper(abnormalLevel))
                        .eq(responsibleUserId != null, InspRectification::getResponsibleUserId, responsibleUserId)
                        .eq(StringUtils.hasText(objectType), InspRectification::getObjectType, support.upper(objectType))
                        .eq(objectId != null, InspRectification::getObjectId, objectId)
                        .and(StringUtils.hasText(keyword), w -> w.like(InspRectification::getRectificationCode, keyword.trim())
                                .or().like(InspRectification::getObjectNameSnapshot, keyword.trim())
                                .or().like(InspRectification::getItemNameSnapshot, keyword.trim())
                                .or().like(InspRectification::getAbnormalTitle, keyword.trim()))
                        .orderByDesc(InspRectification::getId));
    }

    public InspRectification requireRectification(Long id) {
        InspRectification rect = id == null ? null : rectificationMapper.selectById(id);
        if (rect == null) throw new ServiceException("整改单不存在：" + id);
        return rect;
    }

    public Map<String, Object> detail(Long id) {
        InspRectification rect = requireRectification(id);
        List<InspRectificationReview> reviews = reviewMapper.selectList(Wrappers.<InspRectificationReview>lambdaQuery()
                .eq(InspRectificationReview::getRectificationId, id).orderByAsc(InspRectificationReview::getReviewNo));
        List<InspRectificationFile> files = fileMapper.selectList(Wrappers.<InspRectificationFile>lambdaQuery()
                .eq(InspRectificationFile::getRectificationId, id).orderByAsc(InspRectificationFile::getSortNo));
        List<InspRectificationLog> logs = logMapper.selectList(Wrappers.<InspRectificationLog>lambdaQuery()
                .eq(InspRectificationLog::getRectificationId, id).orderByAsc(InspRectificationLog::getOperatedAt));
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("rectification", rect);
        detail.put("reviews", reviews);
        detail.put("files", files);
        detail.put("logs", logs);
        return detail;
    }

    @Transactional(rollbackFor = Exception.class)
    public void assign(Long id, InspActionRequest request) {
        InspRectification rect = requireRectification(id);
        if (!List.of(InspConstants.RECT_PENDING, InspConstants.RECT_IN_PROGRESS).contains(rect.getRectificationStatus())) {
            throw new ServiceException("当前整改状态不允许指派");
        }
        if (request == null) throw new ServiceException("指派参数不能为空");
        OperatorContext op = operator();
        LocalDateTime now = now();
        Map<String, Object> before = snapshot(rect);
        String beforeStatus = rect.getRectificationStatus();
        var update = Wrappers.<InspRectification>lambdaUpdate()
                .eq(InspRectification::getId, id).eq(InspRectification::getRectificationStatus, beforeStatus)
                .set(InspRectification::getUpdateBy, op.getOperatorId())
                .set(InspRectification::getUpdateTime, now);
        if (request.getResponsibleDepartmentId() != null) {
            update.set(InspRectification::getResponsibleDepartmentId, request.getResponsibleDepartmentId());
            update.set(InspRectification::getResponsibleDepartmentNameSnapshot,
                    support.text(request.getResponsibleDepartmentName(), "责任部门名称", 128));
        }
        if (request.getResponsibleUserId() != null) {
            update.set(InspRectification::getResponsibleUserId, request.getResponsibleUserId());
            update.set(InspRectification::getResponsibleUserNameSnapshot,
                    support.text(request.getResponsibleUserName(), "责任人姓名", 128));
        }
        Long targetReviewer = request.getReviewerUserId();
        if (targetReviewer != null) {
            Long responsible = request.getResponsibleUserId() != null ? request.getResponsibleUserId() : rect.getResponsibleUserId();
            if (responsible != null && responsible.equals(targetReviewer)) {
                throw new ServiceException("复查人不能与整改责任人相同");
            }
            update.set(InspRectification::getReviewerUserId, targetReviewer);
            update.set(InspRectification::getReviewerUserNameSnapshot,
                    support.text(request.getReviewerUserName(), "复查人姓名", 128));
        }
        if (StringUtils.hasText(request.getDueAt())) {
            LocalDateTime due = support.parseDateTime(request.getDueAt(), "整改截止时间");
            if (rect.getCurrentDueAt() != null && !due.equals(rect.getCurrentDueAt())) {
                String reason = support.requireText(request.getDueChangeReason(), "截止时间调整原因", 500);
                update.set(InspRectification::getCurrentDueAt, due)
                        .set(InspRectification::getDueChangeReason, reason);
            } else {
                update.set(InspRectification::getCurrentDueAt, due);
            }
        }
        if (request.getRequirement() != null) {
            update.set(InspRectification::getRectificationRequirement, support.text(request.getRequirement(), "整改要求", 2000));
        }
        update.set(InspRectification::getAssignedAt, now);
        int rows = rectificationMapper.update(null, update);
        if (rows == 0) throw new ServiceException("整改状态已变化，请刷新后重试");
        InspRectification after = requireRectification(id);
        writeLog(id, "ASSIGN", before, snapshot(after), request.getRemark() == null ? "指派/调整整改责任" : request.getRemark(), op, now);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateProgress(Long id, InspActionRequest request) {
        InspRectification rect = requireRectification(id);
        if (!List.of(InspConstants.RECT_PENDING, InspConstants.RECT_IN_PROGRESS).contains(rect.getRectificationStatus())) {
            throw new ServiceException("当前整改状态不允许更新处理进展");
        }
        if (request == null) throw new ServiceException("更新参数不能为空");
        OperatorContext op = operator();
        LocalDateTime now = now();
        Map<String, Object> before = snapshot(rect);
        String targetStatus = InspConstants.RECT_IN_PROGRESS;
        var update = Wrappers.<InspRectification>lambdaUpdate()
                .eq(InspRectification::getId, id).eq(InspRectification::getRectificationStatus, rect.getRectificationStatus())
                .set(InspRectification::getRectificationStatus, targetStatus)
                .set(InspRectification::getUpdateBy, op.getOperatorId())
                .set(InspRectification::getUpdateTime, now);
        if (request.getMeasure() != null) {
            update.set(InspRectification::getRectificationMeasure, support.text(request.getMeasure(), "整改措施", 4000));
        }
        if (request.getCompletionDescription() != null) {
            update.set(InspRectification::getCompletionDescription,
                    support.text(request.getCompletionDescription(), "完成说明", 4000));
        }
        int rows = rectificationMapper.update(null, update);
        if (rows == 0) throw new ServiceException("整改状态已变化，请刷新后重试");
        writeLog(id, "UPDATE", before, snapshot(requireRectification(id)),
                request.getRemark() == null ? "更新整改措施" : request.getRemark(), op, now);
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id, InspActionRequest request) {
        InspRectification rect = requireRectification(id);
        if (!List.of(InspConstants.RECT_PENDING, InspConstants.RECT_IN_PROGRESS).contains(rect.getRectificationStatus())) {
            throw new ServiceException("当前整改状态不允许提交复查");
        }
        if (request == null) request = new InspActionRequest();
        OperatorContext op = operator();
        LocalDateTime now = now();
        String measure = request.getMeasure() != null ? support.text(request.getMeasure(), "整改措施", 4000) : rect.getRectificationMeasure();
        String completion = request.getCompletionDescription() != null
                ? support.text(request.getCompletionDescription(), "完成说明", 4000) : rect.getCompletionDescription();
        if (!StringUtils.hasText(measure) && !StringUtils.hasText(completion)) {
            throw new ServiceException("提交复查前必须填写整改措施或完成说明");
        }
        Map<String, Object> before = snapshot(rect);
        int rows = rectificationMapper.update(null, Wrappers.<InspRectification>lambdaUpdate()
                .eq(InspRectification::getId, id).eq(InspRectification::getRectificationStatus, rect.getRectificationStatus())
                .set(InspRectification::getRectificationStatus, InspConstants.RECT_PENDING_REVIEW)
                .set(InspRectification::getRectificationMeasure, measure)
                .set(InspRectification::getCompletionDescription, completion)
                .set(InspRectification::getSubmittedAt, now)
                .set(InspRectification::getUpdateBy, op.getOperatorId())
                .set(InspRectification::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("整改状态已变化，请刷新后重试");
        if (request.getFileIds() != null) {
            for (Long fileId : request.getFileIds()) {
                addFileInternal(id, null, InspConstants.FILE_RECTIFICATION, fileId, null, op, now);
            }
        }
        writeLog(id, "SUBMIT", before, snapshot(requireRectification(id)),
                request.getRemark() == null ? "提交整改复查" : request.getRemark(), op, now);
    }

    @Transactional(rollbackFor = Exception.class)
    public void review(Long id, InspActionRequest request) {
        InspRectification rect = requireRectification(id);
        if (!InspConstants.RECT_PENDING_REVIEW.equals(rect.getRectificationStatus())) {
            throw new ServiceException("仅待复查整改可以复查");
        }
        if (request == null || !StringUtils.hasText(request.getReviewResult())) {
            throw new ServiceException("复查结果不能为空");
        }
        String result = support.requireEnum(request.getReviewResult(), Set.of(InspConstants.REVIEW_PASS, InspConstants.REVIEW_FAIL), "复查结果");
        OperatorContext op = operator();
        if (rect.getResponsibleUserId() != null && rect.getResponsibleUserId().equals(op.getOperatorId())) {
            throw new ServiceException("复查人不能为整改责任人本人");
        }
        if (rect.getReviewerUserId() != null && !rect.getReviewerUserId().equals(op.getOperatorId())) {
            throw new ServiceException("仅指定复查人可执行复查");
        }
        LocalDateTime now = now();
        Map<String, Object> before = snapshot(rect);
        Long reviewCount = reviewMapper.selectCount(Wrappers.<InspRectificationReview>lambdaQuery()
                .eq(InspRectificationReview::getRectificationId, id));
        int reviewNo = (reviewCount == null ? 0 : reviewCount.intValue()) + 1;
        InspRectificationReview review = new InspRectificationReview();
        review.setRectificationId(id);
        review.setReviewNo(reviewNo);
        review.setReviewResult(result);
        review.setReviewRemark(support.text(request.getReviewRemark(), "复查意见", 2000));
        review.setReviewerUserId(op.getOperatorId());
        review.setReviewerNameSnapshot(op.getOperatorName());
        review.setReviewedAt(now);
        review.setCreateBy(op.getOperatorId());
        review.setCreateTime(now);
        review.setUpdateBy(op.getOperatorId());
        review.setUpdateTime(now);
        reviewMapper.insert(review);
        String targetStatus = InspConstants.REVIEW_PASS.equals(result)
                ? InspConstants.RECT_CLOSED : InspConstants.RECT_IN_PROGRESS;
        var update = Wrappers.<InspRectification>lambdaUpdate()
                .eq(InspRectification::getId, id).eq(InspRectification::getRectificationStatus, InspConstants.RECT_PENDING_REVIEW)
                .set(InspRectification::getRectificationStatus, targetStatus)
                .set(InspRectification::getUpdateBy, op.getOperatorId())
                .set(InspRectification::getUpdateTime, now);
        if (InspConstants.RECT_CLOSED.equals(targetStatus)) {
            update.set(InspRectification::getClosedAt, now);
        }
        int rows = rectificationMapper.update(null, update);
        if (rows == 0) throw new ServiceException("整改状态已变化，请刷新后重试");
        if (request.getFileIds() != null) {
            for (Long fileId : request.getFileIds()) {
                addFileInternal(id, review.getId(), InspConstants.FILE_REVIEW, fileId, null, op, now);
            }
        }
        writeLog(id, "REVIEW", before, snapshot(requireRectification(id)),
                request.getReviewRemark() == null ? ("复查结果：" + result) : request.getReviewRemark(), op, now);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, String reason) {
        InspRectification rect = requireRectification(id);
        if (InspConstants.RECT_CLOSED.equals(rect.getRectificationStatus())
                || InspConstants.RECT_CANCELLED.equals(rect.getRectificationStatus())) {
            throw new ServiceException("当前整改状态不允许取消");
        }
        String cancelReason = support.requireText(reason, "取消原因", 500);
        OperatorContext op = operator();
        LocalDateTime now = now();
        Map<String, Object> before = snapshot(rect);
        int rows = rectificationMapper.update(null, Wrappers.<InspRectification>lambdaUpdate()
                .eq(InspRectification::getId, id).eq(InspRectification::getRectificationStatus, rect.getRectificationStatus())
                .set(InspRectification::getRectificationStatus, InspConstants.RECT_CANCELLED)
                .set(InspRectification::getCancelledAt, now)
                .set(InspRectification::getCancelReason, cancelReason)
                .set(InspRectification::getUpdateBy, op.getOperatorId())
                .set(InspRectification::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("整改状态已变化，请刷新后重试");
        writeLog(id, "CANCEL", before, snapshot(requireRectification(id)), cancelReason, op, now);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long addFile(Long id, InspActionRequest request) {
        requireRectification(id);
        if (request == null || request.getFileId() == null) throw new ServiceException("文件ID不能为空");
        OperatorContext op = operator();
        LocalDateTime now = now();
        return addFileInternal(id, request.getReviewId(), request.getFileRole(), request.getFileId(),
                request.getFileName(), op, now);
    }

    private Long addFileInternal(Long rectId, Long reviewId, String role, Long fileId, String fileName,
                                 OperatorContext op, LocalDateTime now) {
        if (fileId == null) throw new ServiceException("文件ID不能为空");
        objectPort.requireUploadFile(fileId);
        String fileRole = support.normalizeEnum(role, Set.of(InspConstants.FILE_RECTIFICATION,
                InspConstants.FILE_REVIEW, InspConstants.FILE_OTHER), "文件角色", InspConstants.FILE_RECTIFICATION);
        if (reviewId != null) {
            InspRectificationReview review = reviewMapper.selectById(reviewId);
            if (review == null || !Objects.equals(review.getRectificationId(), rectId)) {
                throw new ServiceException("复查记录不属于当前整改单");
            }
        }
        Long count = fileMapper.selectCount(Wrappers.<InspRectificationFile>lambdaQuery()
                .eq(InspRectificationFile::getRectificationId, rectId));
        InspRectificationFile file = new InspRectificationFile();
        file.setRectificationId(rectId);
        file.setReviewId(reviewId);
        file.setFileId(fileId);
        file.setFileRole(fileRole);
        file.setFileNameSnapshot(objectPort.resolveFileName(fileId, fileName));
        file.setSortNo(count == null ? 0 : count.intValue());
        file.setCreateBy(op.getOperatorId());
        file.setCreateTime(now);
        file.setUpdateBy(op.getOperatorId());
        file.setUpdateTime(now);
        fileMapper.insert(file);
        return file.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createMaintenanceFollowUp(EamMaintTask task, Long maintenanceRecordId, String title,
                                          String description, String level, Long responsibleUserId,
                                          String responsibleName, Long reviewerUserId, String reviewerName) {
        Long exists = rectificationMapper.selectCount(Wrappers.<InspRectification>lambdaQuery()
                .eq(InspRectification::getSourceType, InspConstants.SOURCE_TYPE_MAINTENANCE)
                .eq(InspRectification::getSourceTaskItemId, task.getId()));
        if (exists != null && exists > 0) {
            InspRectification rect = rectificationMapper.selectOne(Wrappers.<InspRectification>lambdaQuery()
                    .eq(InspRectification::getSourceType, InspConstants.SOURCE_TYPE_MAINTENANCE)
                    .eq(InspRectification::getSourceTaskItemId, task.getId()).last("LIMIT 1"));
            return rect == null ? null : rect.getId();
        }
        if (responsibleUserId != null && responsibleUserId.equals(reviewerUserId)) {
            throw new ServiceException("复查人不能与整改责任人相同");
        }
        OperatorContext op = operator();
        LocalDateTime now = now();
        InspRectification rect = new InspRectification();
        rect.setRectificationCode(numberGenerator.next(InspConstants.NUMBER_RECTIFICATION, null));
        rect.setBusinessDomain(InspConstants.DOMAIN_EAM);
        rect.setSourceType(InspConstants.SOURCE_TYPE_MAINTENANCE);
        rect.setSourceTaskId(task.getId());
        rect.setSourceTaskItemId(task.getId());
        rect.setSourceResultId(maintenanceRecordId);
        rect.setObjectType(InspConstants.OBJECT_EQUIPMENT);
        rect.setObjectId(task.getEquipmentId());
        rect.setObjectCodeSnapshot(task.getEquipmentCodeSnapshot());
        rect.setObjectNameSnapshot(task.getEquipmentNameSnapshot());
        rect.setObjectLocationId(task.getEquipmentLocationId());
        rect.setAbnormalLevel(support.normalizeEnum(level, InspConstants.LEVELS, "异常级别", InspConstants.LEVEL_MEDIUM));
        rect.setAbnormalTitle(support.firstNonBlank(title, "保养异常跟进"));
        rect.setAbnormalDescription(support.requireText(description, "异常说明", 2000));
        rect.setResponsibleUserId(responsibleUserId == null ? task.getAssignedUserId() : responsibleUserId);
        rect.setResponsibleUserNameSnapshot(support.firstNonBlank(responsibleName, task.getAssignedUserNameSnapshot()));
        rect.setReviewerUserId(reviewerUserId);
        rect.setReviewerUserNameSnapshot(reviewerName);
        rect.setOriginalDueAt(now.plusDays(3));
        rect.setCurrentDueAt(rect.getOriginalDueAt());
        rect.setRectificationRequirement(description);
        rect.setRectificationStatus(InspConstants.RECT_PENDING);
        rect.setAssignedAt(now);
        rect.setCreateBy(op.getOperatorId());
        rect.setCreateTime(now);
        rect.setUpdateBy(op.getOperatorId());
        rect.setUpdateTime(now);
        rectificationMapper.insert(rect);
        writeLog(rect.getId(), "UPDATE", null, snapshot(rect), "保养验收异常生成整改", op, now);
        return rect.getId();
    }

    private void writeLog(Long rectId, String action, Map<String, Object> before, Map<String, Object> after,
                          String remark, OperatorContext op, LocalDateTime now) {
        InspRectificationLog log = new InspRectificationLog();
        log.setRectificationId(rectId);
        log.setActionType(action);
        log.setBeforeData(before == null ? null : support.toJson(before));
        log.setAfterData(after == null ? null : support.toJson(after));
        log.setActionRemark(support.text(remark, "操作备注", 1000));
        log.setOperatorId(op.getOperatorId());
        log.setOperatorNameSnapshot(op.getOperatorName());
        log.setOperatedAt(now);
        log.setCreateBy(op.getOperatorId());
        log.setCreateTime(now);
        log.setUpdateBy(op.getOperatorId());
        log.setUpdateTime(now);
        logMapper.insert(log);
    }

    private Map<String, Object> snapshot(InspRectification rect) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("rectificationStatus", rect.getRectificationStatus());
        map.put("responsibleDepartmentId", rect.getResponsibleDepartmentId() == null ? null : String.valueOf(rect.getResponsibleDepartmentId()));
        map.put("responsibleDepartmentName", rect.getResponsibleDepartmentNameSnapshot());
        map.put("responsibleUserId", rect.getResponsibleUserId() == null ? null : String.valueOf(rect.getResponsibleUserId()));
        map.put("responsibleUserName", rect.getResponsibleUserNameSnapshot());
        map.put("reviewerUserId", rect.getReviewerUserId() == null ? null : String.valueOf(rect.getReviewerUserId()));
        map.put("reviewerUserName", rect.getReviewerUserNameSnapshot());
        map.put("currentDueAt", rect.getCurrentDueAt() == null ? null : rect.getCurrentDueAt().toString());
        map.put("rectificationRequirement", rect.getRectificationRequirement());
        map.put("rectificationMeasure", rect.getRectificationMeasure());
        map.put("completionDescription", rect.getCompletionDescription());
        return map;
    }
}
