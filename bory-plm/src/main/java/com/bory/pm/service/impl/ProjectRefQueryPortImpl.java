package com.bory.pm.service.impl;

import com.bory.common.port.ProjectRefQueryPort;
import com.bory.pm.domain.Project;
import com.bory.pm.mapper.ProjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@link ProjectRefQueryPort} 的 PLM 侧适配：项目主档只读引用。
 * <p>
 * ProjectMapper 的 {@code @TableLogic(is_deleted)} 使已删除项目在 selectById 中天然
 * 返回 null，与端口口径「不存在或已删除返回 null」一致，不提供写入口。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class ProjectRefQueryPortImpl implements ProjectRefQueryPort
{
    @Autowired
    private ProjectMapper projectMapper;

    @Override
    public ProjectRef findById(Long projectId)
    {
        if (projectId == null)
        {
            return null;
        }
        Project project = projectMapper.selectById(projectId);
        if (project == null)
        {
            return null;
        }
        return new ProjectRef(project.getId(), project.getProjectNo(), project.getProjectName(),
                project.getStatus(), project.getClosureStatus());
    }
}
