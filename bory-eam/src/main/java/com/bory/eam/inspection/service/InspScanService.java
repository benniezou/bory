package com.bory.eam.inspection.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.InspTask;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.mapper.InspTaskMapper;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 扫码点检：按二维码对象编码解析主档，并定位当前登录人可执行的开单任务。 */
@Service
public class InspScanService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final InspObjectPort objectPort;
    private final InspTaskMapper taskMapper;
    private final InspTaskService taskService;
    private final InspSupport support;

    public InspScanService(InspObjectPort objectPort, InspTaskMapper taskMapper,
                           InspTaskService taskService, InspSupport support) {
        this.objectPort = objectPort;
        this.taskMapper = taskMapper;
        this.taskService = taskService;
        this.support = support;
    }

    public Map<String, Object> scanDetail(String objectType, String code, Long taskId) {
        String type = support.requireEnum(objectType, InspConstants.OBJECT_TYPES, "对象类型");
        String normalizedCode = support.requireText(code, "二维码编码", 128);
        InspObjectRow object = objectPort.requireObjectByCode(type, normalizedCode);
        Long operatorId = OperatorContext.current().getOperatorId();
        taskService.refreshForQuery();
        List<InspTask> found = taskMapper.selectList(Wrappers.<InspTask>lambdaQuery()
                .eq(InspTask::getObjectType, type)
                .eq(InspTask::getObjectId, object.getId())
                .eq(InspTask::getAssigneeId, operatorId)
                .in(InspTask::getTaskStatus, InspConstants.TASK_OPEN_STATUSES)
                .orderByAsc(InspTask::getDueAt)
                .orderByAsc(InspTask::getScheduledAt)
                .orderByDesc(InspTask::getId));
        List<InspTask> tasks = found == null ? new ArrayList<>() : new ArrayList<>(found);
        tasks.sort(Comparator
                .comparing(InspTask::getDueAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(InspTask::getScheduledAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(InspTask::getId, Comparator.nullsLast(Comparator.reverseOrder())));

        List<Map<String, Object>> summaries = new ArrayList<>();
        for (InspTask task : tasks) {
            summaries.add(taskSummary(task));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("object", objectView(type, object));
        result.put("tasks", summaries);
        if (taskId != null) {
            InspTask selected = tasks.stream()
                    .filter(task -> taskId.equals(task.getId()))
                    .findFirst()
                    .orElseThrow(() -> new ServiceException("任务不属于当前扫码对象或当前用户无权执行：" + taskId));
            result.put("detail", taskService.taskDetail(selected.getId()));
        } else if (tasks.size() == 1) {
            result.put("detail", taskService.taskDetail(tasks.get(0).getId()));
        }
        return result;
    }

    private Map<String, Object> objectView(String type, InspObjectRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("objectType", type);
        view.put("id", String.valueOf(row.getId()));
        view.put("code", row.getCode());
        view.put("name", row.getName());
        view.put("status", row.getStatus());
        if (InspConstants.OBJECT_EQUIPMENT.equals(type)) {
            view.put("assetCode", row.getAssetCode());
            view.put("category", row.getCategory());
            view.put("model", row.getModel());
            view.put("locationName", row.getLocationName());
            view.put("lineName", row.getLineName());
            view.put("responsiblePerson", row.getResponsiblePerson());
        } else {
            view.put("address", row.getAddress());
            view.put("managerName", row.getManagerName());
        }
        return view;
    }

    private Map<String, Object> taskSummary(InspTask task) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("id", String.valueOf(task.getId()));
        summary.put("taskCode", task.getTaskCode());
        summary.put("businessDomain", task.getBusinessDomain());
        summary.put("itemUsage", task.getItemUsage());
        summary.put("taskStatus", task.getTaskStatus());
        summary.put("scheduledDate", formatDate(task.getScheduledDate()));
        summary.put("scheduledAt", formatDateTime(task.getScheduledAt()));
        summary.put("dueAt", formatDateTime(task.getDueAt()));
        summary.put("isOverdue", task.getIsOverdue());
        summary.put("overdueMinutes", task.getOverdueMinutes());
        summary.put("assigneeId", task.getAssigneeId() == null ? null : String.valueOf(task.getAssigneeId()));
        summary.put("assigneeNameSnapshot", task.getAssigneeNameSnapshot());
        summary.put("templateId", task.getTemplateId() == null ? null : String.valueOf(task.getTemplateId()));
        summary.put("templateName", snapshotText(task, "templateName"));
        summary.put("planName", snapshotText(task, "planName"));
        summary.put("formStyle", snapshotText(task, "formStyle"));
        summary.put("objectType", task.getObjectType());
        summary.put("objectId", String.valueOf(task.getObjectId()));
        summary.put("objectCodeSnapshot", task.getObjectCodeSnapshot());
        summary.put("objectNameSnapshot", task.getObjectNameSnapshot());
        return summary;
    }

    private String snapshotText(InspTask task, String key) {
        if (task == null || !StringUtils.hasText(task.getTaskSnapshot())) return null;
        try {
            JsonNode node = support.readJson(task.getTaskSnapshot(), "任务快照");
            if (node == null || !node.isObject()) return null;
            JsonNode value = node.get(key);
            return value == null || value.isNull() ? null : value.asText(null);
        } catch (Exception ex) {
            return null;
        }
    }

    private String formatDate(LocalDate value) {
        return value == null ? null : value.toString();
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? null : value.format(DATE_TIME);
    }
}
