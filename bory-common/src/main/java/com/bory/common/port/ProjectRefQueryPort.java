package com.bory.common.port;

/**
 * PM 项目主档只读端口（project_id 下沉方案 A）。
 * <p>
 * 消费方定义形状、提供方（bory-plm）适配实现；只回传项目关联守卫所需的引用字段，
 * 不提供写入口，避免 MES/QMS/EAM 直读 pm_project Mapper/实体（P0-2 教训，
 * 仿 {@link MaterialRefQueryPort} 范式）。已删除（is_deleted=2）项目视为不存在。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface ProjectRefQueryPort
{
    /**
     * 按主键读取项目引用；id 为空、项目不存在或已删除返回 null。
     */
    ProjectRef findById(Long projectId);

    /**
     * 项目引用快照（PM 状态实测双字段：status 5 值 + closureStatus，见 pm-spec §4.3）。
     *
     * @param id            项目主键（pm_project.id）
     * @param projectNo     项目编号
     * @param projectName   项目名称
     * @param status        项目状态：DRAFT/ACTIVE/ON_HOLD/CANCELLED/CLOSED
     * @param closureStatus 结项状态：NOT_STARTED/CHECKING/READY/CLOSED/REJECTED
     */
    final class ProjectRef
    {
        private final Long id;
        private final String projectNo;
        private final String projectName;
        private final String status;
        private final String closureStatus;

        public ProjectRef(Long id, String projectNo, String projectName, String status, String closureStatus)
        {
            this.id = id;
            this.projectNo = projectNo;
            this.projectName = projectName;
            this.status = status;
            this.closureStatus = closureStatus;
        }

        public Long getId()
        {
            return id;
        }

        public String getProjectNo()
        {
            return projectNo;
        }

        public String getProjectName()
        {
            return projectName;
        }

        public String getStatus()
        {
            return status;
        }

        public String getClosureStatus()
        {
            return closureStatus;
        }
    }
}
