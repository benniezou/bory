package com.bory.pm.domain.vo;

import com.bory.pm.domain.ProjectRequirement;
import java.util.List;

/**
 * 需求详情（当前版本 + 同需求编号的全部版本，按版本号倒序）
 *
 * @author bory
 * @date 2026-12-08
 */
public class RequirementDetailVO
{
    private ProjectRequirement requirement;
    private List<ProjectRequirement> versions;

    public ProjectRequirement getRequirement() { return requirement; }
    public void setRequirement(ProjectRequirement requirement) { this.requirement = requirement; }
    public List<ProjectRequirement> getVersions() { return versions; }
    public void setVersions(List<ProjectRequirement> versions) { this.versions = versions; }
}
