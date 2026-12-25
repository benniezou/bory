package com.bory.eam.inspection.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.OperatorContext;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.inspection.dto.InspResultInput;
import com.bory.eam.inspection.dto.InspRuleInput;
import com.bory.eam.inspection.dto.InspRuleOutcome;
import com.bory.eam.inspection.dto.InspTaskSaveRequest;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspRuleEvaluator;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** 巡检任务执行、提交即完成、逾期刷新与巡检记录查询。 */
@Service
public class InspTaskService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final long OVERDUE_REFRESH_MS = 30_000L;

    private final InspTaskMapper taskMapper;
    private final InspTaskItemMapper taskItemMapper;
    private final InspResultMapper resultMapper;
    private final InspResultHistoryMapper historyMapper;
    private final InspResultFileMapper resultFileMapper;
    private final InspPlanMapper planMapper;
    private final InspTemplateMapper templateMapper;
    private final InspObjectPort objectPort;
    private final InspRuleEvaluator ruleEvaluator;
    private final InspTaskGenerationService generationService;
    private final InspSupport support;
    private final AuditTrail auditTrail;
    private final AtomicLong lastOverdueRun = new AtomicLong(0L);

    public InspTaskService(InspTaskMapper taskMapper, InspTaskItemMapper taskItemMapper,
                           InspResultMapper resultMapper, InspResultHistoryMapper historyMapper,
                           InspResultFileMapper resultFileMapper, InspPlanMapper planMapper,
                           InspTemplateMapper templateMapper, InspObjectPort objectPort,
                           InspRuleEvaluator ruleEvaluator, InspTaskGenerationService generationService,
                           InspSupport support, AuditTrail auditTrail) {
        this.taskMapper = taskMapper;
        this.taskItemMapper = taskItemMapper;
        this.resultMapper = resultMapper;
        this.historyMapper = historyMapper;
        this.resultFileMapper = resultFileMapper;
        this.planMapper = planMapper;
        this.templateMapper = templateMapper;
        this.objectPort = objectPort;
        this.ruleEvaluator = ruleEvaluator;
        this.generationService = generationService;
        this.support = support;
        this.auditTrail = auditTrail;
    }

    private OperatorContext operator() {
        return OperatorContext.current();
    }

    private LocalDateTime now() {
        return LocalDateTime.now();
    }

    private void lazyRefresh() {
        if (generationService != null) {
            generationService.triggerDueGenerationIfNeeded();
        }
        long nowMs = System.currentTimeMillis();
        long last = lastOverdueRun.get();
        if (nowMs - last < OVERDUE_REFRESH_MS) return;
        if (!lastOverdueRun.compareAndSet(last, nowMs)) return;
        try {
            refreshOverdue();
        } catch (Exception ignored) {
            // 懒刷新失败不影响主流程，列表/详情仍正常返回
        }
    }

    /** 查询入口（列表/扫码）调用：按节流触发到期生成并刷新逾期状态。 */
    public void refreshForQuery() {
        lazyRefresh();
    }

    // ------------------------------------------------------------ 任务查询与执行

    @Transactional(rollbackFor = Exception.class)
    public IPage<InspTask> pageTasks(Integer pageNum, Integer pageSize, String businessDomain, String itemUsage,
                                     String taskStatus, String objectType, Long objectId, Long assigneeId,
                                     Integer isOverdue, String keyword, String startDate, String endDate) {
        lazyRefresh();
        LocalDateTime from = StringUtils.hasText(startDate)
                ? support.parseDate(startDate, "开始日期").atStartOfDay() : null;
        LocalDateTime to = StringUtils.hasText(endDate)
                ? support.parseDate(endDate, "结束日期").plusDays(1).atStartOfDay() : null;
        return taskMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspTask>lambdaQuery()
                        .eq(StringUtils.hasText(businessDomain), InspTask::getBusinessDomain, support.upper(businessDomain))
                        .eq(StringUtils.hasText(itemUsage), InspTask::getItemUsage, support.upper(itemUsage))
                        .eq(StringUtils.hasText(taskStatus), InspTask::getTaskStatus, support.upper(taskStatus))
                        .eq(StringUtils.hasText(objectType), InspTask::getObjectType, support.upper(objectType))
                        .eq(objectId != null, InspTask::getObjectId, objectId)
                        .eq(assigneeId != null, InspTask::getAssigneeId, assigneeId)
                        .eq(isOverdue != null, InspTask::getIsOverdue, isOverdue)
                        .ge(from != null, InspTask::getScheduledAt, from)
                        .lt(to != null, InspTask::getScheduledAt, to)
                        .and(StringUtils.hasText(keyword), w -> w.like(InspTask::getTaskCode, keyword.trim())
                                .or().like(InspTask::getObjectNameSnapshot, keyword.trim())
                                .or().like(InspTask::getObjectCodeSnapshot, keyword.trim()))
                        .orderByDesc(InspTask::getId));
    }

    public InspTask requireTask(Long id) {
        InspTask task = id == null ? null : taskMapper.selectById(id);
        if (task == null) throw new ServiceException("检查任务不存在：" + id);
        return task;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> taskDetail(Long id) {
        lazyRefresh();
        InspTask task = requireTask(id);
        Long opId = currentOperatorIdOrNull();
        if (InspConstants.TASK_PENDING.equals(task.getTaskStatus()) && opId != null
                && opId.equals(task.getAssigneeId())) {
            autoStartTask(task, opId);
            task = requireTask(id);
        }
        Map<String, Object> detail = buildItemDetail(task);
        Long operatorId = opId;
        boolean editable = operatorId != null && operatorId.equals(task.getAssigneeId())
                && InspConstants.TASK_OPEN_STATUSES.contains(task.getTaskStatus());
        detail.put("editable", editable);
        detail.put("assignee", operatorId != null && operatorId.equals(task.getAssigneeId()));
        return detail;
    }

    private Map<String, Object> buildItemDetail(InspTask task) {
        List<InspTaskItem> items = taskItemMapper.selectList(Wrappers.<InspTaskItem>lambdaQuery()
                .eq(InspTaskItem::getTaskId, task.getId())
                .orderByAsc(InspTaskItem::getSortNo).orderByAsc(InspTaskItem::getId));
        List<InspResult> results = resultMapper.selectList(Wrappers.<InspResult>lambdaQuery()
                .eq(InspResult::getTaskId, task.getId()));
        List<InspResultFile> files = resultFileMapper.selectList(Wrappers.<InspResultFile>lambdaQuery()
                .eq(InspResultFile::getTaskId, task.getId()).orderByAsc(InspResultFile::getSortNo));
        Map<Long, InspResult> resultMap = new LinkedHashMap<>();
        for (InspResult result : results == null ? List.<InspResult>of() : results) {
            resultMap.put(result.getTaskItemId(), result);
        }
        Map<Long, List<InspResultFile>> fileMap = new LinkedHashMap<>();
        for (InspResultFile file : files == null ? List.<InspResultFile>of() : files) {
            fileMap.computeIfAbsent(file.getTaskItemId(), k -> new ArrayList<>()).add(file);
        }
        List<Map<String, Object>> itemViews = new ArrayList<>();
        for (InspTaskItem item : items == null ? List.<InspTaskItem>of() : items) {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("item", item);
            view.put("result", resultMap.get(item.getId()));
            view.put("files", fileMap.getOrDefault(item.getId(), List.of()));
            itemViews.add(view);
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("task", task);
        detail.put("snapshot", snapshotMap(task));
        detail.put("items", itemViews);
        return detail;
    }

    private void autoStartTask(InspTask task, Long operatorId) {
        if (!InspConstants.TASK_PENDING.equals(task.getTaskStatus())) return;
        OperatorContext op = operator();
        LocalDateTime now = now();
        int rows = taskMapper.update(null, Wrappers.<InspTask>lambdaUpdate()
                .eq(InspTask::getId, task.getId())
                .eq(InspTask::getTaskStatus, InspConstants.TASK_PENDING)
                .set(InspTask::getTaskStatus, InspConstants.TASK_IN_PROGRESS)
                .set(InspTask::getStartedAt, now)
                .set(InspTask::getUpdateBy, op.getOperatorId())
                .set(InspTask::getUpdateTime, now));
        if (rows > 0) {
            auditTrail.logStatus("INSP_TASK", task.getId(), "BUSINESS", InspConstants.TASK_PENDING,
                    InspConstants.TASK_IN_PROGRESS, "TASK_START", op, null);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void startTask(Long id) {
        InspTask task = requireTask(id);
        if (!InspConstants.TASK_PENDING.equals(task.getTaskStatus())) {
            throw new ServiceException("仅待执行任务可以开始执行");
        }
        OperatorContext op = operator();
        if (task.getAssigneeId() == null || !task.getAssigneeId().equals(op.getOperatorId())) {
            throw new ServiceException("仅指定执行人可开始执行该任务");
        }
        LocalDateTime now = now();
        int rows = taskMapper.update(null, Wrappers.<InspTask>lambdaUpdate()
                .eq(InspTask::getId, id).eq(InspTask::getTaskStatus, InspConstants.TASK_PENDING)
                .set(InspTask::getTaskStatus, InspConstants.TASK_IN_PROGRESS)
                .set(InspTask::getStartedAt, now)
                .set(InspTask::getUpdateBy, op.getOperatorId())
                .set(InspTask::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("任务状态已变化，请刷新后重试");
        auditTrail.logStatus("INSP_TASK", id, "BUSINESS", InspConstants.TASK_PENDING,
                InspConstants.TASK_IN_PROGRESS, "TASK_START", op, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveDraft(Long id, InspTaskSaveRequest request) {
        saveOrSubmit(id, request, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public void submitTask(Long id, InspTaskSaveRequest request) {
        saveOrSubmit(id, request, true);
    }

    private void saveOrSubmit(Long id, InspTaskSaveRequest request, boolean submit) {
        InspTask task = requireTask(id);
        if (!InspConstants.TASK_OPEN_STATUSES.contains(task.getTaskStatus())) {
            throw new ServiceException("当前任务状态不允许保存或提交");
        }
        if (request == null) throw new ServiceException("请求内容不能为空");
        OperatorContext op = operator();
        if (task.getAssigneeId() == null || !task.getAssigneeId().equals(op.getOperatorId())) {
            throw new ServiceException("仅指定执行人可填写任务结果");
        }
        int currentVersion = task.getSubmitVersion() == null ? 0 : task.getSubmitVersion();
        if (request.getSubmitVersion() == null || request.getSubmitVersion() != currentVersion) {
            throw new ServiceException("任务提交版本已变化，请刷新后重试");
        }
        List<InspTaskItem> taskItems = taskItemMapper.selectList(Wrappers.<InspTaskItem>lambdaQuery()
                .eq(InspTaskItem::getTaskId, id).orderByAsc(InspTaskItem::getSortNo).orderByAsc(InspTaskItem::getId));
        if (taskItems == null) taskItems = List.of();
        Map<Long, InspTaskItem> itemMap = new LinkedHashMap<>();
        for (InspTaskItem item : taskItems) itemMap.put(item.getId(), item);
        Map<Long, InspResultInput> inputMap = new LinkedHashMap<>();
        for (InspResultInput input : request.getResults() == null ? List.<InspResultInput>of() : request.getResults()) {
            if (input == null || input.getTaskItemId() == null) throw new ServiceException("结果行缺少任务项目ID");
            if (!itemMap.containsKey(input.getTaskItemId())) {
                throw new ServiceException("结果行不属于当前任务：" + input.getTaskItemId());
            }
            if (inputMap.put(input.getTaskItemId(), input) != null) {
                throw new ServiceException("结果行重复：" + input.getTaskItemId());
            }
        }
        List<InspResult> existingResults = resultMapper.selectList(Wrappers.<InspResult>lambdaQuery()
                .eq(InspResult::getTaskId, id));
        Map<Long, InspResult> resultByItem = new HashMap<>();
        for (InspResult result : existingResults == null ? List.<InspResult>of() : existingResults) {
            resultByItem.put(result.getTaskItemId(), result);
        }
        List<InspResultFile> existingFiles = resultFileMapper.selectList(Wrappers.<InspResultFile>lambdaQuery()
                .eq(InspResultFile::getTaskId, id));
        Map<Long, Integer> fileCountByItem = new HashMap<>();
        for (InspResultFile file : existingFiles == null ? List.<InspResultFile>of() : existingFiles) {
            fileCountByItem.merge(file.getTaskItemId(), 1, Integer::sum);
        }
        LocalDateTime now = now();
        String submitRemark = support.text(request.getRemark(), "备注", 500);
        List<PreparedResult> prepared = new ArrayList<>();
        for (InspTaskItem item : taskItems) {
            InspResultInput input = inputMap.get(item.getId());
            if (input == null) {
                if (submit && isRequired(item)) {
                    throw new ServiceException("必填项目未填写结果：" + item.getItemNameSnapshot());
                }
                continue;
            }
            PreparedResult row = prepareResult(item, input, submit, resultByItem.get(item.getId()),
                    fileCountByItem.getOrDefault(item.getId(), 0));
            if (row != null) prepared.add(row);
        }
        for (PreparedResult row : prepared) {
            persistPrepared(task, row, submit, submitRemark, op, now);
        }
        String fromStatus = task.getTaskStatus();
        String targetStatus = submit ? InspConstants.TASK_COMPLETED : InspConstants.TASK_IN_PROGRESS;
        var update = Wrappers.<InspTask>lambdaUpdate()
                .eq(InspTask::getId, id).eq(InspTask::getSubmitVersion, currentVersion)
                .eq(InspTask::getTaskStatus, fromStatus)
                .set(InspTask::getSubmitVersion, currentVersion + 1)
                .set(InspTask::getUpdateBy, op.getOperatorId())
                .set(InspTask::getUpdateTime, now);
        if (!InspConstants.TASK_IN_PROGRESS.equals(fromStatus)) {
            update.set(InspTask::getStartedAt, task.getStartedAt() == null ? now : task.getStartedAt())
                    .set(InspTask::getTaskStatus, targetStatus);
        } else if (submit) {
            update.set(InspTask::getTaskStatus, targetStatus);
        }
        if (request.getRemark() != null) update.set(InspTask::getRemark, submitRemark);
        if (submit) {
            update.set(InspTask::getSubmittedAt, now).set(InspTask::getCompletedAt, now);
        }
        if (task.getDueAt() != null && now.isAfter(task.getDueAt())) {
            update.set(InspTask::getIsOverdue, 1)
                    .set(InspTask::getOverdueAt, task.getOverdueAt() == null ? now : task.getOverdueAt())
                    .set(InspTask::getOverdueMinutes,
                            Math.max(0L, Duration.between(task.getDueAt(), now).toMinutes()));
        }
        int rows = taskMapper.update(null, update);
        if (rows == 0) throw new ServiceException("任务状态或版本已变化，请刷新后重试");
        if (!fromStatus.equals(targetStatus)) {
            auditTrail.logStatus("INSP_TASK", id, "BUSINESS", fromStatus, targetStatus,
                    submit ? "TASK_SUBMIT" : "TASK_START", op, submit ? submitRemark : null);
        }
    }

    private static final class PreparedResult {
        private final InspTaskItem item;
        private final InspResult existing;
        private final boolean clear;
        private final boolean abnormal;
        private final String finalStatus;
        private final String valueJson;
        private final String valueText;
        private final BigDecimal numericValue;
        private final String unitSnapshot;
        private final String abnormalReason;
        private final String remark;
        private final List<Long> fileIds;
        private final String itemStatus;
        private final BigDecimal latitude;
        private final BigDecimal longitude;
        private final BigDecimal locationAccuracy;

        private PreparedResult(InspTaskItem item, InspResult existing, boolean clear, boolean abnormal,
                               String finalStatus, String valueJson, String valueText, BigDecimal numericValue,
                               String unitSnapshot, String abnormalReason, String remark, List<Long> fileIds,
                               String itemStatus, BigDecimal latitude, BigDecimal longitude,
                               BigDecimal locationAccuracy) {
            this.item = item;
            this.existing = existing;
            this.clear = clear;
            this.abnormal = abnormal;
            this.finalStatus = finalStatus;
            this.valueJson = valueJson;
            this.valueText = valueText;
            this.numericValue = numericValue;
            this.unitSnapshot = unitSnapshot;
            this.abnormalReason = abnormalReason;
            this.remark = remark;
            this.fileIds = fileIds;
            this.itemStatus = itemStatus;
            this.latitude = latitude;
            this.longitude = longitude;
            this.locationAccuracy = locationAccuracy;
        }
    }

    private PreparedResult prepareResult(InspTaskItem item, InspResultInput input, boolean submit,
                                         InspResult existing, int existingFileCount) {
        String name = item.getItemNameSnapshot();
        JsonNode cfg = support.readJson(item.getFieldConfigSnapshot(), "控件配置");
        String itemType = itemTypeOf(item, cfg);
        String statusIn = support.upper(input.getResultStatus());
        if (InspConstants.RESULT_NA.equals(statusIn)) {
            throw new ServiceException("该项目不允许标记不适用：" + name);
        }
        if (statusIn != null && !InspConstants.RESULT_PASS.equals(statusIn)
                && !InspConstants.RESULT_FAIL.equals(statusIn)) {
            throw new ServiceException("结果状态不合法：" + input.getResultStatus());
        }
        boolean abnormalInput = Integer.valueOf(1).equals(input.getIsAbnormal())
                || InspConstants.RESULT_FAIL.equals(statusIn);
        List<Long> normalizedFiles = null;
        if (input.getFileIds() != null) {
            LinkedHashSet<Long> deduped = new LinkedHashSet<>();
            for (Long fileId : input.getFileIds()) {
                if (fileId == null) continue;
                objectPort.requireUploadFile(fileId);
                deduped.add(fileId);
            }
            normalizedFiles = new ArrayList<>(deduped);
            if ("IMAGE".equals(itemType)) {
                int maxCount = cfgInt(cfg, "maxCount", 4);
                if (normalizedFiles.size() > maxCount) {
                    throw new ServiceException("照片数量不能超过 " + maxCount + " 张：" + name);
                }
            }
        }
        String valueJson = null;
        String valueText = null;
        BigDecimal numericValue = null;
        String unitSnapshot = null;
        switch (itemType) {
            case "TEXT":
            case "REMARK": {
                String raw = input.getValueText();
                String text = StringUtils.hasText(raw) ? raw.trim() : null;
                int maxLen = cfgInt(cfg, "maxLength", "REMARK".equals(itemType) ? 500 : 200);
                if (text != null && text.length() > maxLen) {
                    throw new ServiceException("文本长度不能超过 " + maxLen + " 字：" + name);
                }
                valueText = text;
                break;
            }
            case "NUMBER": {
                BigDecimal numeric = input.getNumericValue();
                String rawText = StringUtils.hasText(input.getValueText()) ? input.getValueText().trim() : null;
                String rawJson = StringUtils.hasText(input.getValueJson()) ? input.getValueJson().trim() : null;
                if (numeric == null && rawText != null) numeric = parseNumber(rawText);
                if (numeric == null && rawJson != null) {
                    String jsonText = rawJson;
                    if (jsonText.startsWith("\"") && jsonText.endsWith("\"") && jsonText.length() >= 2) {
                        jsonText = jsonText.substring(1, jsonText.length() - 1);
                    }
                    numeric = parseNumber(jsonText);
                }
                if (numeric == null && (rawText != null || rawJson != null)) {
                    throw new ServiceException("数值型项目必须填写有效数值：" + name);
                }
                numericValue = numeric;
                valueText = numeric == null ? null
                        : (rawText != null ? rawText : numeric.stripTrailingZeros().toPlainString());
                unitSnapshot = cfgText(cfg, "unit", null);
                break;
            }
            case "BOOLEAN": {
                String trueLabel = cfgText(cfg, "trueLabel", "正常");
                String falseLabel = cfgText(cfg, "falseLabel", "异常");
                boolean hasRaw = StringUtils.hasText(input.getValueText()) || StringUtils.hasText(input.getValueJson());
                Boolean bool = parseBoolean(input.getValueText(), input.getValueJson(), trueLabel, falseLabel);
                if (hasRaw && bool == null) {
                    throw new ServiceException("布尔型项目格式不正确：" + name);
                }
                if (bool != null) {
                    valueText = bool ? trueLabel : falseLabel;
                    valueJson = bool ? "true" : "false";
                }
                break;
            }
            case "SELECT": {
                String raw = input.getValueText();
                if (!StringUtils.hasText(raw)) raw = rawTextFromJson(input.getValueJson());
                String selected = StringUtils.hasText(raw) ? raw.trim() : null;
                if (selected != null) {
                    List<Map<String, Object>> options = optionList(cfg);
                    if (!options.isEmpty()) {
                        boolean matched = false;
                        for (Map<String, Object> option : options) {
                            if (selected.equals(String.valueOf(option.get("optionValue")))) {
                                matched = true;
                                break;
                            }
                        }
                        if (!matched) throw new ServiceException("选项值不合法：" + name);
                    }
                }
                valueText = selected;
                break;
            }
            case "DATETIME": {
                String raw = input.getValueText();
                if (!StringUtils.hasText(raw)) raw = rawTextFromJson(input.getValueJson());
                valueText = normalizeDateTime(raw, name);
                break;
            }
            case "IMAGE":
            default:
                break;
        }
        String remark = input.getRemark() == null ? null : support.text(input.getRemark(), "备注", 1000);
        String reason = input.getAbnormalReason() == null ? null
                : support.text(input.getAbnormalReason(), "异常描述", 1000);
        boolean hasValue;
        if ("IMAGE".equals(itemType)) {
            hasValue = normalizedFiles != null ? !normalizedFiles.isEmpty() : existingFileCount > 0;
        } else {
            hasValue = valueText != null || numericValue != null || valueJson != null;
        }
        boolean hasNewFiles = normalizedFiles != null && !normalizedFiles.isEmpty();
        boolean anyContent = hasValue || abnormalInput || hasNewFiles || remark != null || reason != null;
        if (!anyContent) {
            if (submit && isRequired(item)) {
                if ("IMAGE".equals(itemType)) throw new ServiceException("必填项目未上传照片：" + name);
                if ("NUMBER".equals(itemType)) throw new ServiceException("数值型项目必须填写有效数值：" + name);
                throw new ServiceException("必填项目未填写结果：" + name);
            }
            if (existing != null && normalizedFiles != null && normalizedFiles.isEmpty()) {
                return new PreparedResult(item, existing, true, false, null, null, null, null,
                        null, null, null, normalizedFiles, InspConstants.ITEM_PENDING,
                        null, null, null);
            }
            if (existing != null) {
                return new PreparedResult(item, existing, true, false, null, null, null, null,
                        null, null, null, null, InspConstants.ITEM_PENDING,
                        null, null, null);
            }
            return null;
        }
        if (submit && isRequired(item) && !hasValue) {
            if ("IMAGE".equals(itemType)) throw new ServiceException("必填项目未上传照片：" + name);
            if ("NUMBER".equals(itemType)) throw new ServiceException("数值型项目必须填写有效数值：" + name);
            throw new ServiceException("必填项目未填写结果：" + name);
        }
        boolean abnormal = abnormalInput;
        if (hasValue) {
            boolean canEvaluate = !"NUMBER".equals(itemType) || numericValue != null;
            if (canEvaluate) {
                InspRuleInput ruleInput = "BOOLEAN".equals(itemType)
                        ? new InspRuleInput(null, valueText, numericValue)
                        : new InspRuleInput(valueJson, valueText, numericValue);
                InspRuleOutcome outcome = ruleEvaluator.evaluate(item.getRuleSnapshot(), ruleInput);
                abnormal = abnormal || outcome.isAbnormal();
            }
        }
        if (abnormal && submit && Integer.valueOf(1).equals(item.getRequirePhoto())) {
            int photoCount = normalizedFiles != null ? normalizedFiles.size() : existingFileCount;
            if (photoCount == 0) {
                throw new ServiceException("异常项目必须上传照片：" + name);
            }
        }
        String finalStatus = abnormal ? InspConstants.RESULT_FAIL : InspConstants.RESULT_PASS;
        String itemStatus = abnormal ? InspConstants.ITEM_FAILED : InspConstants.ITEM_COMPLETED;
        String abnormalReason = abnormal ? reason : null;
        return new PreparedResult(item, existing, false, abnormal, finalStatus, valueJson, valueText,
                numericValue, unitSnapshot, abnormalReason, remark, normalizedFiles, itemStatus,
                input.getLatitude(), input.getLongitude(), input.getLocationAccuracy());
    }

    private void persistPrepared(InspTask task, PreparedResult row, boolean submit, String submitRemark,
                                 OperatorContext op, LocalDateTime now) {
        InspTaskItem item = row.item;
        if (row.clear) {
            if (row.existing != null) {
                resultFileMapper.delete(Wrappers.<InspResultFile>lambdaQuery()
                        .eq(InspResultFile::getTaskItemId, item.getId()));
                resultMapper.deleteById(row.existing.getId());
            }
            updateTaskItemStatus(item, InspConstants.ITEM_PENDING, op, now);
            return;
        }
        InspResult result;
        if (row.existing == null) {
            result = new InspResult();
            result.setTaskId(task.getId());
            result.setTaskItemId(item.getId());
            result.setResultStatus(row.finalStatus);
            result.setValueJson(row.valueJson);
            result.setValueText(row.valueText);
            result.setNumericValue(row.numericValue);
            result.setUnitSnapshot(row.unitSnapshot);
            result.setIsAbnormal(row.abnormal ? 1 : 0);
            result.setAbnormalLevel(row.abnormal ? InspConstants.LEVEL_MEDIUM : null);
            result.setAbnormalReason(row.abnormalReason);
            result.setRemark(row.remark);
            result.setSourceType(InspConstants.SOURCE_MANUAL);
            result.setSourceLogId(null);
            result.setCollectedAt(now);
            result.setCollectedBy(op.getOperatorId());
            result.setCollectedByNameSnapshot(op.getOperatorName());
            result.setLatitude(row.latitude);
            result.setLongitude(row.longitude);
            result.setLocationAccuracy(row.locationAccuracy);
            result.setSubmitted(submit ? 1 : 0);
            result.setResultVersion(1);
            result.setCreateBy(op.getOperatorId());
            result.setCreateTime(now);
            result.setUpdateBy(op.getOperatorId());
            result.setUpdateTime(now);
            resultMapper.insert(result);
        } else {
            result = row.existing;
            Map<String, Object> before = resultSnapshot(result);
            int previousVersion = result.getResultVersion() == null ? 1 : result.getResultVersion();
            result.setResultStatus(row.finalStatus);
            result.setValueJson(row.valueJson);
            result.setValueText(row.valueText);
            result.setNumericValue(row.numericValue);
            result.setUnitSnapshot(row.unitSnapshot);
            result.setIsAbnormal(row.abnormal ? 1 : 0);
            result.setAbnormalLevel(row.abnormal ? InspConstants.LEVEL_MEDIUM : null);
            result.setAbnormalReason(row.abnormalReason);
            result.setRemark(row.remark);
            result.setSourceType(InspConstants.SOURCE_MANUAL);
            result.setCollectedAt(now);
            result.setCollectedBy(op.getOperatorId());
            result.setCollectedByNameSnapshot(op.getOperatorName());
            result.setLatitude(row.latitude);
            result.setLongitude(row.longitude);
            result.setLocationAccuracy(row.locationAccuracy);
            result.setSubmitted(submit ? 1 : 0);
            result.setUpdateBy(op.getOperatorId());
            result.setUpdateTime(now);
            Map<String, Object> after = resultSnapshot(result);
            InspResultHistory history = new InspResultHistory();
            history.setResultId(result.getId());
            history.setTaskId(task.getId());
            history.setTaskItemId(item.getId());
            history.setVersionNo(previousVersion);
            history.setBeforeData(before == null ? null : support.toJson(before));
            history.setAfterData(support.toJson(after));
            history.setChangeReason(row.remark != null ? row.remark : submitRemark);
            history.setChangeType("UPDATE");
            history.setOperatorId(op.getOperatorId());
            history.setOperatorNameSnapshot(op.getOperatorName());
            history.setOperatedAt(now);
            history.setCreateBy(op.getOperatorId());
            history.setCreateTime(now);
            history.setUpdateBy(op.getOperatorId());
            history.setUpdateTime(now);
            historyMapper.insert(history);
            int rows = resultMapper.update(null, Wrappers.<InspResult>lambdaUpdate()
                    .eq(InspResult::getId, result.getId())
                    .eq(InspResult::getResultVersion, previousVersion)
                    .set(InspResult::getResultStatus, row.finalStatus)
                    .set(InspResult::getValueJson, row.valueJson)
                    .set(InspResult::getValueText, row.valueText)
                    .set(InspResult::getNumericValue, row.numericValue)
                    .set(InspResult::getUnitSnapshot, row.unitSnapshot)
                    .set(InspResult::getIsAbnormal, row.abnormal ? 1 : 0)
                    .set(InspResult::getAbnormalLevel, row.abnormal ? InspConstants.LEVEL_MEDIUM : null)
                    .set(InspResult::getAbnormalReason, row.abnormalReason)
                    .set(InspResult::getRemark, row.remark)
                    .set(InspResult::getSourceType, InspConstants.SOURCE_MANUAL)
                    .set(InspResult::getCollectedAt, now)
                    .set(InspResult::getCollectedBy, op.getOperatorId())
                    .set(InspResult::getCollectedByNameSnapshot, op.getOperatorName())
                    .set(InspResult::getLatitude, row.latitude)
                    .set(InspResult::getLongitude, row.longitude)
                    .set(InspResult::getLocationAccuracy, row.locationAccuracy)
                    .set(InspResult::getSubmitted, submit ? 1 : 0)
                    .set(InspResult::getResultVersion, previousVersion + 1)
                    .set(InspResult::getUpdateBy, op.getOperatorId())
                    .set(InspResult::getUpdateTime, now));
            if (rows == 0) throw new ServiceException("结果已被他人修改，请刷新后重试");
            result.setResultVersion(previousVersion + 1);
        }
        if (row.fileIds != null) {
            resultFileMapper.delete(Wrappers.<InspResultFile>lambdaQuery()
                    .eq(InspResultFile::getTaskItemId, item.getId()));
            int sort = 0;
            for (Long fileId : row.fileIds) {
                InspResultFile file = new InspResultFile();
                file.setResultId(result.getId());
                file.setTaskId(task.getId());
                file.setTaskItemId(item.getId());
                file.setFileId(fileId);
                file.setFileRole(InspConstants.FILE_RESULT);
                file.setFileNameSnapshot(objectPort.resolveFileName(fileId, null));
                file.setSortNo(sort++);
                file.setCreateBy(op.getOperatorId());
                file.setCreateTime(now);
                file.setUpdateBy(op.getOperatorId());
                file.setUpdateTime(now);
                resultFileMapper.insert(file);
            }
        }
        updateTaskItemStatus(item, row.itemStatus, op, now);
    }

    private Map<String, Object> resultSnapshot(InspResult r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("resultStatus", r.getResultStatus());
        map.put("valueJson", r.getValueJson());
        map.put("valueText", r.getValueText());
        map.put("numericValue", r.getNumericValue() == null ? null : r.getNumericValue().toPlainString());
        map.put("unitSnapshot", r.getUnitSnapshot());
        map.put("isAbnormal", r.getIsAbnormal());
        map.put("abnormalLevel", r.getAbnormalLevel());
        map.put("abnormalReason", r.getAbnormalReason());
        map.put("remark", r.getRemark());
        map.put("resultVersion", r.getResultVersion());
        return map;
    }

    private boolean isRequired(InspTaskItem item) {
        return Integer.valueOf(1).equals(item.getIsRequired());
    }

    private String itemTypeOf(InspTaskItem item, JsonNode cfg) {
        String dataType = support.upper(item.getDataTypeSnapshot());
        if (InspConstants.DATA_TYPE_TEXT.equals(dataType)) {
            return cfg != null && cfg.path("multiline").asBoolean(false) ? "REMARK" : "TEXT";
        }
        if (InspConstants.DATA_TYPE_NUMBER.equals(dataType)) return "NUMBER";
        if (InspConstants.DATA_TYPE_BOOLEAN.equals(dataType)) return "BOOLEAN";
        if (InspConstants.DATA_TYPE_SINGLE_SELECT.equals(dataType)) return "SELECT";
        if (InspConstants.DATA_TYPE_DATETIME.equals(dataType) || InspConstants.DATA_TYPE_DATE.equals(dataType)) {
            return "DATETIME";
        }
        if (InspConstants.DATA_TYPE_FILE.equals(dataType)) return "IMAGE";
        if (InspConstants.DATA_TYPE_MULTI_SELECT.equals(dataType)) return "SELECT";
        return "TEXT";
    }

    private String cfgText(JsonNode cfg, String field, String fallback) {
        if (cfg != null && cfg.hasNonNull(field)) {
            String value = cfg.get(field).asText(null);
            if (StringUtils.hasText(value)) return value.trim();
        }
        return fallback;
    }

    private int cfgInt(JsonNode cfg, String field, int fallback) {
        if (cfg != null && cfg.hasNonNull(field)) {
            int value = cfg.get(field).asInt(fallback);
            if (value > 0) return value;
        }
        return fallback;
    }

    private List<Map<String, Object>> optionList(JsonNode cfg) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (cfg == null) return list;
        JsonNode opts = cfg.get("options");
        if (opts == null || !opts.isArray()) return list;
        for (JsonNode o : opts) {
            if (o == null || !o.isObject()) continue;
            String val = o.path("optionValue").asText(null);
            if (!StringUtils.hasText(val)) val = o.path("optionLabel").asText(null);
            if (!StringUtils.hasText(val)) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("optionValue", val);
            m.put("optionLabel", o.path("optionLabel").asText(val));
            m.put("isAbnormal", o.path("isAbnormal").asInt(0));
            m.put("isDefault", o.path("isDefault").asInt(0));
            list.add(m);
        }
        return list;
    }

    private BigDecimal parseNumber(String text) {
        if (!StringUtils.hasText(text)) return null;
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Boolean parseBoolean(String valueText, String valueJson, String trueLabel, String falseLabel) {
        String raw = StringUtils.hasText(valueText) ? valueText.trim() : null;
        if (raw == null && StringUtils.hasText(valueJson)) {
            String json = valueJson.trim();
            if (json.startsWith("\"") && json.endsWith("\"") && json.length() >= 2) {
                json = json.substring(1, json.length() - 1);
            }
            raw = json.trim();
        }
        if (!StringUtils.hasText(raw)) return null;
        if (raw.equalsIgnoreCase("true") || raw.equals("1") || raw.equalsIgnoreCase("yes")
                || raw.equalsIgnoreCase("是") || raw.equals(trueLabel)) return true;
        if (raw.equalsIgnoreCase("false") || raw.equals("0") || raw.equalsIgnoreCase("no")
                || raw.equalsIgnoreCase("否") || raw.equals(falseLabel)) return false;
        return null;
    }

    private String rawTextFromJson(String valueJson) {
        if (!StringUtils.hasText(valueJson)) return null;
        try {
            JsonNode node = support.mapper().readTree(valueJson);
            if (node == null || node.isNull()) return null;
            if (node.isArray()) return node.size() == 0 ? null : node.get(0).asText(null);
            if (node.isObject()) return null;
            return node.asText(null);
        } catch (Exception ex) {
            return valueJson.trim();
        }
    }

    private String normalizeDateTime(String raw, String name) {
        if (!StringUtils.hasText(raw)) return null;
        String text = raw.trim();
        try {
            return LocalDateTime.parse(text, DATE_TIME).format(DATE_TIME);
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(text).format(DATE_TIME);
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).format(DATE_TIME);
        } catch (Exception ignored) {
        }
        try {
            return LocalDate.parse(text).atStartOfDay().format(DATE_TIME);
        } catch (Exception ignored) {
        }
        throw new ServiceException("日期时间格式不正确：" + name);
    }

    private void updateTaskItemStatus(InspTaskItem item, String itemStatus, OperatorContext op, LocalDateTime now) {
        if (itemStatus == null || itemStatus.equals(item.getItemStatus())) return;
        int version = item.getVersion() == null ? 0 : item.getVersion();
        int rows = taskItemMapper.update(null, Wrappers.<InspTaskItem>lambdaUpdate()
                .eq(InspTaskItem::getId, item.getId()).eq(InspTaskItem::getVersion, version)
                .set(InspTaskItem::getItemStatus, itemStatus)
                .set(InspTaskItem::getVersion, version + 1)
                .set(InspTaskItem::getUpdateBy, op.getOperatorId())
                .set(InspTaskItem::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("任务项目已被他人修改：" + item.getItemNameSnapshot());
    }

    // ------------------------------------------------------------ 逾期刷新与自动取消

    /** 刷新逾期：KEEP_OPEN 仅标记逾期可继续执行；CANCEL_ON_OVERDUE 自动取消。 */
    @Transactional(rollbackFor = Exception.class)
    public int refreshOverdue() {
        OperatorContext op = operator();
        return refreshOverdue(op, now());
    }

    private int refreshOverdue(OperatorContext op, LocalDateTime now) {
        List<InspTask> tasks = taskMapper.selectList(Wrappers.<InspTask>lambdaQuery()
                .in(InspTask::getTaskStatus, InspConstants.TASK_OPEN_STATUSES)
                .isNotNull(InspTask::getDueAt).lt(InspTask::getDueAt, now));
        if (tasks == null || tasks.isEmpty()) return 0;
        int count = 0;
        for (InspTask task : tasks) {
            long minutes = Math.max(0L, Duration.between(task.getDueAt(), now).toMinutes());
            String policy = snapshotText(task, "overduePolicy");
            if (InspConstants.OVERDUE_CANCEL_ON_OVERDUE.equals(policy)) {
                String fromStatus = task.getTaskStatus();
                int rows = taskMapper.update(null, Wrappers.<InspTask>lambdaUpdate()
                        .eq(InspTask::getId, task.getId())
                        .in(InspTask::getTaskStatus, InspConstants.TASK_OPEN_STATUSES)
                        .set(InspTask::getTaskStatus, InspConstants.TASK_CANCELLED)
                        .set(InspTask::getIsOverdue, 1)
                        .set(InspTask::getOverdueAt, task.getOverdueAt() == null ? now : task.getOverdueAt())
                        .set(InspTask::getOverdueMinutes, minutes)
                        .set(InspTask::getCancelledAt, now)
                        .set(InspTask::getCancelReason, "逾期自动取消")
                        .set(InspTask::getUpdateBy, op.getOperatorId())
                        .set(InspTask::getUpdateTime, now));
                if (rows > 0) {
                    count++;
                    auditTrail.logStatus("INSP_TASK", task.getId(), "BUSINESS", fromStatus,
                            InspConstants.TASK_CANCELLED, "TASK_OVERDUE_CANCEL", op, "逾期自动取消");
                }
            } else if (!Integer.valueOf(1).equals(task.getIsOverdue())) {
                int rows = taskMapper.update(null, Wrappers.<InspTask>lambdaUpdate()
                        .eq(InspTask::getId, task.getId())
                        .in(InspTask::getTaskStatus, InspConstants.TASK_OPEN_STATUSES)
                        .set(InspTask::getIsOverdue, 1)
                        .set(InspTask::getOverdueAt, task.getOverdueAt() == null ? now : task.getOverdueAt())
                        .set(InspTask::getOverdueMinutes, minutes)
                        .set(InspTask::getUpdateBy, op.getOperatorId())
                        .set(InspTask::getUpdateTime, now));
                count += rows;
            }
        }
        return count;
    }

    // ------------------------------------------------------------ 巡检记录（只读已完成任务）

    public IPage<Map<String, Object>> pageRecords(Integer pageNum, Integer pageSize, String taskCode, String keyword,
                                                  String objectType, Long objectId, Long planId, Long templateId,
                                                  Long assigneeId, String result, String startDate, String endDate) {
        String resultFilter = support.upper(result);
        if (resultFilter != null && !InspConstants.RECORD_PASS.equals(resultFilter)
                && !InspConstants.RECORD_FAIL.equals(resultFilter)) {
            throw new ServiceException("结果筛选不合法：" + result);
        }
        LocalDateTime from = StringUtils.hasText(startDate)
                ? support.parseDate(startDate, "开始日期").atStartOfDay() : null;
        LocalDateTime to = StringUtils.hasText(endDate)
                ? support.parseDate(endDate, "结束日期").plusDays(1).atStartOfDay() : null;
        LambdaQueryWrapper<InspTask> query = Wrappers.<InspTask>lambdaQuery()
                .eq(InspTask::getTaskStatus, InspConstants.TASK_COMPLETED)
                .like(StringUtils.hasText(taskCode), InspTask::getTaskCode, taskCode == null ? null : taskCode.trim())
                .eq(StringUtils.hasText(objectType), InspTask::getObjectType, support.upper(objectType))
                .eq(objectId != null, InspTask::getObjectId, objectId)
                .eq(planId != null, InspTask::getPlanId, planId)
                .eq(templateId != null, InspTask::getTemplateId, templateId)
                .eq(assigneeId != null, InspTask::getAssigneeId, assigneeId)
                .ge(from != null, InspTask::getSubmittedAt, from)
                .lt(to != null, InspTask::getSubmittedAt, to)
                .and(StringUtils.hasText(keyword), w -> w.like(InspTask::getTaskCode, keyword.trim())
                        .or().like(InspTask::getObjectNameSnapshot, keyword.trim())
                        .or().like(InspTask::getObjectCodeSnapshot, keyword.trim()))
                .orderByDesc(InspTask::getSubmittedAt).orderByDesc(InspTask::getId);
        if (InspConstants.RECORD_FAIL.equals(resultFilter)) {
            query.inSql(InspTask::getId, "SELECT task_id FROM insp_result WHERE is_abnormal = 1");
        } else if (InspConstants.RECORD_PASS.equals(resultFilter)) {
            query.notInSql(InspTask::getId, "SELECT task_id FROM insp_result WHERE is_abnormal = 1");
        }
        IPage<InspTask> taskPage = taskMapper.selectPage(
                new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)), query);
        List<InspTask> tasks = taskPage.getRecords() == null ? List.of() : taskPage.getRecords();
        Map<Long, List<InspResult>> resultsByTask = loadResultsByTask(tasks);
        Map<Long, InspPlan> planMap = loadPlans(tasks);
        Map<Long, InspTemplate> templateMap = loadTemplates(tasks);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (InspTask task : tasks) rows.add(recordRow(task, resultsByTask.getOrDefault(task.getId(), List.of()),
                planMap.get(task.getPlanId()), templateMap.get(task.getTemplateId())));
        Page<Map<String, Object>> out = new Page<>(taskPage.getCurrent(), taskPage.getSize(), taskPage.getTotal());
        out.setRecords(rows);
        return out;
    }

    public Map<String, Object> recordDetail(Long id) {
        InspTask task = requireTask(id);
        if (!InspConstants.TASK_COMPLETED.equals(task.getTaskStatus())) {
            throw new ServiceException("仅已完成任务可以查看巡检记录");
        }
        List<InspResult> results = resultMapper.selectList(Wrappers.<InspResult>lambdaQuery()
                .eq(InspResult::getTaskId, id));
        int abnormalCount = 0;
        for (InspResult result : results == null ? List.<InspResult>of() : results) {
            if (Integer.valueOf(1).equals(result.getIsAbnormal())) abnormalCount++;
        }
        Map<String, Object> detail = buildItemDetail(task);
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("resultStatus", abnormalCount > 0 ? InspConstants.RECORD_FAIL : InspConstants.RECORD_PASS);
        record.put("abnormalCount", abnormalCount);
        record.put("filledCount", results == null ? 0 : results.size());
        detail.put("record", record);
        return detail;
    }

    private Map<String, Object> recordRow(InspTask task, List<InspResult> results,
                                          InspPlan plan, InspTemplate template) {
        Map<String, Object> snapshot = snapshotMap(task);
        int abnormalCount = 0;
        for (InspResult result : results) {
            if (Integer.valueOf(1).equals(result.getIsAbnormal())) abnormalCount++;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", String.valueOf(task.getId()));
        row.put("taskId", String.valueOf(task.getId()));
        row.put("taskCode", task.getTaskCode());
        row.put("businessDomain", task.getBusinessDomain());
        row.put("itemUsage", task.getItemUsage());
        row.put("planId", task.getPlanId() == null ? null : String.valueOf(task.getPlanId()));
        row.put("planName", snapshot.get("planName") != null ? snapshot.get("planName")
                : (plan == null ? null : plan.getPlanName()));
        row.put("templateId", task.getTemplateId() == null ? null : String.valueOf(task.getTemplateId()));
        row.put("templateName", snapshot.get("templateName") != null ? snapshot.get("templateName")
                : (template == null ? null : template.getTemplateName()));
        row.put("templateCode", snapshot.get("templateCode") != null ? snapshot.get("templateCode")
                : (template == null ? null : template.getTemplateCode()));
        row.put("formStyle", snapshot.get("formStyle") != null ? snapshot.get("formStyle")
                : (template == null ? null : template.getFormStyle()));
        row.put("objectType", task.getObjectType());
        row.put("objectId", String.valueOf(task.getObjectId()));
        row.put("objectCodeSnapshot", task.getObjectCodeSnapshot());
        row.put("objectNameSnapshot", task.getObjectNameSnapshot());
        row.put("assigneeId", task.getAssigneeId() == null ? null : String.valueOf(task.getAssigneeId()));
        row.put("assigneeNameSnapshot", task.getAssigneeNameSnapshot());
        row.put("departmentNameSnapshot", task.getDepartmentNameSnapshot());
        row.put("scheduledDate", task.getScheduledDate() == null ? null : task.getScheduledDate().toString());
        row.put("scheduledAt", task.getScheduledAt() == null ? null : task.getScheduledAt().format(DATE_TIME));
        row.put("dueAt", task.getDueAt() == null ? null : task.getDueAt().format(DATE_TIME));
        row.put("startedAt", task.getStartedAt() == null ? null : task.getStartedAt().format(DATE_TIME));
        row.put("submittedAt", task.getSubmittedAt() == null ? null : task.getSubmittedAt().format(DATE_TIME));
        row.put("completedAt", task.getCompletedAt() == null ? null : task.getCompletedAt().format(DATE_TIME));
        row.put("isOverdue", task.getIsOverdue());
        row.put("overdueMinutes", task.getOverdueMinutes());
        row.put("taskStatus", task.getTaskStatus());
        row.put("resultStatus", abnormalCount > 0 ? InspConstants.RECORD_FAIL : InspConstants.RECORD_PASS);
        row.put("abnormalCount", abnormalCount);
        row.put("filledCount", results.size());
        return row;
    }

    private Map<Long, List<InspResult>> loadResultsByTask(List<InspTask> tasks) {
        Map<Long, List<InspResult>> map = new HashMap<>();
        if (tasks == null || tasks.isEmpty()) return map;
        List<Long> ids = tasks.stream().map(InspTask::getId).filter(Objects::nonNull).toList();
        if (ids.isEmpty()) return map;
        List<InspResult> results = resultMapper.selectList(Wrappers.<InspResult>lambdaQuery()
                .in(InspResult::getTaskId, ids));
        for (InspResult result : results == null ? List.<InspResult>of() : results) {
            map.computeIfAbsent(result.getTaskId(), k -> new ArrayList<>()).add(result);
        }
        return map;
    }

    private Map<Long, InspPlan> loadPlans(List<InspTask> tasks) {
        Map<Long, InspPlan> map = new HashMap<>();
        List<Long> ids = tasks.stream().map(InspTask::getPlanId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return map;
        List<InspPlan> plans = planMapper.selectBatchIds(ids);
        for (InspPlan plan : plans == null ? List.<InspPlan>of() : plans) map.put(plan.getId(), plan);
        return map;
    }

    private Map<Long, InspTemplate> loadTemplates(List<InspTask> tasks) {
        Map<Long, InspTemplate> map = new HashMap<>();
        List<Long> ids = tasks.stream().map(InspTask::getTemplateId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return map;
        List<InspTemplate> templates = templateMapper.selectBatchIds(ids);
        for (InspTemplate template : templates == null ? List.<InspTemplate>of() : templates) {
            map.put(template.getId(), template);
        }
        return map;
    }

    // ------------------------------------------------------------ 快照工具

    private Long currentOperatorIdOrNull() {
        try {
            return operator().getOperatorId();
        } catch (Exception ex) {
            return null;
        }
    }

    private Map<String, Object> snapshotMap(InspTask task) {
        if (task == null || !StringUtils.hasText(task.getTaskSnapshot())) return new LinkedHashMap<>();
        try {
            Map<String, Object> map = support.mapper().readValue(task.getTaskSnapshot(),
                    new TypeReference<Map<String, Object>>() { });
            return map == null ? new LinkedHashMap<>() : map;
        } catch (Exception ex) {
            return new LinkedHashMap<>();
        }
    }

    private String snapshotText(InspTask task, String key) {
        Object value = snapshotMap(task).get(key);
        return value == null ? null : String.valueOf(value);
    }
}
