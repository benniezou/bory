package com.bory.pm.domain.vo;

import com.bory.pm.domain.PmProjectBomHistory;
import com.bory.pm.domain.PmProjectBomLink;
import com.bory.pm.domain.PmProjectRdProfile;
import java.util.List;

/**
 * 研发概览（研发扩展档 + 生效BOM关联 + BOM变更履历）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmRdDetailVO
{
    private PmProjectRdProfile profile;
    private PmProjectBomLink bomLink;
    private List<PmProjectBomHistory> bomHistories;

    public PmProjectRdProfile getProfile() { return profile; }
    public void setProfile(PmProjectRdProfile profile) { this.profile = profile; }
    public PmProjectBomLink getBomLink() { return bomLink; }
    public void setBomLink(PmProjectBomLink bomLink) { this.bomLink = bomLink; }
    public List<PmProjectBomHistory> getBomHistories() { return bomHistories; }
    public void setBomHistories(List<PmProjectBomHistory> bomHistories) { this.bomHistories = bomHistories; }
}
