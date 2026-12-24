package com.bory.pm.domain.vo;

import com.bory.pm.domain.FileObject;
import com.bory.pm.domain.FileVersion;
import java.util.List;

/**
 * 文件详情（对象 + 全部版本）
 *
 * @author bory
 * @date 2026-12-08
 */
public class FileDetailVO
{
    private FileObject file;
    private List<FileVersion> versions;

    public FileObject getFile() { return file; }
    public void setFile(FileObject file) { this.file = file; }
    public List<FileVersion> getVersions() { return versions; }
    public void setVersions(List<FileVersion> versions) { this.versions = versions; }
}
