package com.bory.pm.domain.vo;

import com.bory.pm.domain.PmFileObject;
import com.bory.pm.domain.PmFileVersion;
import java.util.List;

/**
 * 文件详情（对象 + 全部版本）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmFileDetailVO
{
    private PmFileObject file;
    private List<PmFileVersion> versions;

    public PmFileObject getFile() { return file; }
    public void setFile(PmFileObject file) { this.file = file; }
    public List<PmFileVersion> getVersions() { return versions; }
    public void setVersions(List<PmFileVersion> versions) { this.versions = versions; }
}
