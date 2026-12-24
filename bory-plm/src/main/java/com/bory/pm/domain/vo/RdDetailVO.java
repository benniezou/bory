package com.bory.pm.domain.vo;

import com.bory.pm.domain.ProjectBomHistory;
import com.bory.pm.domain.ProjectBomLink;
import com.bory.pm.domain.ProjectRdProfile;
import java.util.List;

/**
 * 研发概览（研发扩展档 + 生效BOM关联 + BOM变更履历）
 *
 * @author bory
 * @date 2026-12-08
 */
public class RdDetailVO
{
    private ProjectRdProfile profile;
    private ProjectBomLink bomLink;
    private List<ProjectBomHistory> bomHistories;

    public ProjectRdProfile getProfile() { return profile; }
    public void setProfile(ProjectRdProfile profile) { this.profile = profile; }
    public ProjectBomLink getBomLink() { return bomLink; }
    public void setBomLink(ProjectBomLink bomLink) { this.bomLink = bomLink; }
    public List<ProjectBomHistory> getBomHistories() { return bomHistories; }
    public void setBomHistories(List<ProjectBomHistory> bomHistories) { this.bomHistories = bomHistories; }
}
