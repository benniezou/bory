package com.bory.dataproc.support;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OrgSyncTargetsTest
{
    @Test
    void recognizesHrOrgInAnyCaseOrSchemaQualification()
    {
        assertTrue(OrgSyncTargets.isManaged("hr_org"));
        assertTrue(OrgSyncTargets.isManaged(" HR_ORG "));
        assertTrue(OrgSyncTargets.isManaged("aerps.hr_org"));
        assertTrue(OrgSyncTargets.isManaged("`aerps`.`HR_ORG`"));
    }

    @Test
    void ignoresOtherOrMissingTables()
    {
        assertFalse(OrgSyncTargets.isManaged(null));
        assertFalse(OrgSyncTargets.isManaged(""));
        assertFalse(OrgSyncTargets.isManaged("sys_dept"));
        assertFalse(OrgSyncTargets.isManaged("hr_org_change_log"));
        assertFalse(OrgSyncTargets.isManaged("hr_organization"));
    }
}
