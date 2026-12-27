package com.bory.common.port;

/**
 * 检验任务（qm_inspection_task）只读引用端口。
 * <p>
 * 消费方定义形状、提供方（bory-qms）适配实现；只读，不提供写入口，
 * 避免消费模块（如 bory-plm Q118 检验批次关联）直引 QMS Mapper（A02-004）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface InspectionTaskRefQueryPort
{
    /** 按主键读取检验任务引用；null 或不存在（含逻辑删除）返回 null */
    InspectionTaskRef findById(Long id);

    /**
     * 检验任务引用快照（跨模块守卫所需最小字段集）。
     *
     * @param id             检验任务主键
     * @param taskNo         任务单号（落库快照用）
     * @param taskStatus     任务状态（CANCELLED=取消态）
     * @param inspectionType 检验类型（IQC/IPQC/FQC/OQC）
     */
    final class InspectionTaskRef
    {
        private final Long id;
        private final String taskNo;
        private final String taskStatus;
        private final String inspectionType;

        public InspectionTaskRef(Long id, String taskNo, String taskStatus, String inspectionType)
        {
            this.id = id;
            this.taskNo = taskNo;
            this.taskStatus = taskStatus;
            this.inspectionType = inspectionType;
        }

        public Long getId()
        {
            return id;
        }

        public String getTaskNo()
        {
            return taskNo;
        }

        public String getTaskStatus()
        {
            return taskStatus;
        }

        public String getInspectionType()
        {
            return inspectionType;
        }
    }
}
