package com.bory.pm.domain.vo;

import com.bory.pm.domain.PmProjectRequirement;
import java.util.List;

/**
 * 需求详情（当前版本 + 同需求编号的全部版本，按版本号倒序）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmRequirementDetailVO
{
    private PmProjectRequirement requirement;
    private List<PmProjectRequirement> versions;

    public PmProjectRequirement getRequirement() { return requirement; }
    public void setRequirement(PmProjectRequirement requirement) { this.requirement = requirement; }
    public List<PmProjectRequirement> getVersions() { return versions; }
    public void setVersions(List<PmProjectRequirement> versions) { this.versions = versions; }
}
