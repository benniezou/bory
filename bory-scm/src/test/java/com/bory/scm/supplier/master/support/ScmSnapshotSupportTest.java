package com.bory.scm.supplier.master.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ScmSnapshotSupportTest
{
    @Test
    void buildsDeterministicJsonAndSha256Digest()
    {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("supplierName", "测试供应商");
        root.put("profileVersion", 1);

        ScmSnapshotSupport.Snapshot first = ScmSnapshotSupport.build(root);
        ScmSnapshotSupport.Snapshot second = ScmSnapshotSupport.build(root);

        assertEquals("{\"supplierName\":\"测试供应商\",\"profileVersion\":1}", first.json());
        assertEquals(first.digest(), second.digest());
        assertEquals(ScmSnapshotSupport.sha256(first.json()), first.digest());
        assertTrue(first.digest().matches("[0-9a-f]{64}"));
    }
}
