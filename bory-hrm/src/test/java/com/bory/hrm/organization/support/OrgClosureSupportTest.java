package com.bory.hrm.organization.support;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class OrgClosureSupportTest {

    @Test
    void buildRowsForNewOrg_shouldAppendSelfRowAndOffsetParentDepths() {
        List<OrgClosureSupport.ClosureRow> parentRows = List.of(
                new OrgClosureSupport.ClosureRow(1L, 1L, 0),
                new OrgClosureSupport.ClosureRow(1L, 2L, 1),
                new OrgClosureSupport.ClosureRow(2L, 2L, 0));
        List<OrgClosureSupport.ClosureRow> rows = OrgClosureSupport.buildRowsForNewOrg(parentRows, 9L);
        assertEquals(4, rows.size());
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(1L, 9L, 2)));
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(2L, 9L, 1)));
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(9L, 9L, 0)));
    }

    @Test
    void rebuildRowsForMove_shouldCrossProductAncestorsWithSubtree() {
        List<OrgClosureSupport.ClosureRow> newParentAncestors = List.of(
                new OrgClosureSupport.ClosureRow(3L, 3L, 0),
                new OrgClosureSupport.ClosureRow(1L, 3L, 1));
        List<OrgClosureSupport.ClosureRow> subtree = List.of(
                new OrgClosureSupport.ClosureRow(5L, 5L, 0),
                new OrgClosureSupport.ClosureRow(5L, 8L, 1));
        List<OrgClosureSupport.ClosureRow> rows = OrgClosureSupport.rebuildRowsForMove(newParentAncestors, subtree);
        assertEquals(4, rows.size());
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(3L, 5L, 1)));
        assertTrue(rows.contains(new OrgClosureSupport.ClosureRow(1L, 8L, 3)));
    }

    @Test
    void isInSubtree_shouldDetectCycle() {
        List<OrgClosureSupport.ClosureRow> subtree = List.of(
                new OrgClosureSupport.ClosureRow(5L, 5L, 0),
                new OrgClosureSupport.ClosureRow(5L, 8L, 1));
        assertTrue(OrgClosureSupport.isInSubtree(subtree, 8L));
        assertFalse(OrgClosureSupport.isInSubtree(subtree, 6L));
    }
}
