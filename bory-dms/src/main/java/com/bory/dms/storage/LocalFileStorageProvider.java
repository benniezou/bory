package com.bory.dms.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;

/**
 * 本地磁盘存储实现。
 * <p>
 * 根目录下约定子目录：objects/（正式对象）、temp/（临时/分片）、quarantine/（隔离）、preview/（预览缓存）、trash/（回收）。
 * 存储 Key 只允许相对路径，禁止绝对路径、盘符与 ".." 穿越；物理路径全部由服务端生成。
 * </p>
 */
public class LocalFileStorageProvider implements FileStorageProvider
{
    public static final String STORAGE_TYPE = "LOCAL";

    private final Path root;

    public LocalFileStorageProvider(String rootPath)
    {
        if (rootPath == null || rootPath.isBlank())
        {
            throw new IllegalStateException("bory.file.storage.local.root-path 未配置");
        }
        this.root = Paths.get(rootPath).toAbsolutePath().normalize();
        ensureRootUsable(this.root);
    }

    private static void ensureRootUsable(Path root)
    {
        Path probe = null;
        try
        {
            Files.createDirectories(root);
            if (!Files.isDirectory(root))
            {
                throw new IllegalStateException("bory.file.storage.local.root-path 不是目录: " + root);
            }
            probe = Files.createTempFile(root, ".bory-write-probe-", ".tmp");
        }
        catch (IOException e)
        {
            throw new IllegalStateException("bory.file.storage.local.root-path 不可用或不可写: " + root, e);
        }
        finally
        {
            deleteQuietly(probe);
        }
    }

    public Path getRoot()
    {
        return root;
    }

    @Override
    public StorageResult put(InputStream inputStream, String storageKey, long fileSize, String contentType)
    {
        Path target = resolvePath(storageKey);
        Path temp = null;
        try
        {
            Files.createDirectories(target.getParent());
            Path tempDir = resolvePath("temp");
            Files.createDirectories(tempDir);
            temp = tempDir.resolve("upload-" + UUID.randomUUID() + ".tmp");
            long written = copy(inputStream, temp);
            moveInto(temp, target);
            temp = null;
            return new StorageResult(STORAGE_TYPE, storageKey, written);
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "存储写入失败", e);
        }
        finally
        {
            deleteQuietly(temp);
        }
    }

    @Override
    public InputStream get(String storageKey)
    {
        Path path = resolvePath(storageKey);
        if (!Files.isRegularFile(path))
        {
            throw new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND);
        }
        try
        {
            return Files.newInputStream(path);
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "存储读取失败", e);
        }
    }

    @Override
    public void delete(String storageKey)
    {
        Path path = resolvePath(storageKey);
        try
        {
            Files.deleteIfExists(path);
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "存储删除失败", e);
        }
    }

    @Override
    public boolean exists(String storageKey)
    {
        return Files.isRegularFile(resolvePath(storageKey));
    }

    @Override
    public StorageMetadata getMetadata(String storageKey)
    {
        Path path = resolvePath(storageKey);
        if (!Files.isRegularFile(path))
        {
            return new StorageMetadata(storageKey, false, 0L, 0L);
        }
        try
        {
            return new StorageMetadata(storageKey, true, Files.size(path), Files.getLastModifiedTime(path).toMillis());
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "存储元数据读取失败", e);
        }
    }

    @Override
    public Path locate(String storageKey)
    {
        return resolvePath(storageKey);
    }

    @Override
    public void move(String sourceKey, String targetKey)
    {
        Path source = resolvePath(sourceKey);
        Path target = resolvePath(targetKey);
        if (!Files.isRegularFile(source))
        {
            throw new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND);
        }
        try
        {
            Files.createDirectories(target.getParent());
            moveInto(source, target);
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "存储移动失败", e);
        }
    }

    @Override
    public boolean isReady()
    {
        if (!Files.isDirectory(root))
        {
            return false;
        }
        Path probe = null;
        try
        {
            probe = Files.createTempFile(root, ".bory-ready-probe-", ".tmp");
            return true;
        }
        catch (IOException e)
        {
            return false;
        }
        finally
        {
            deleteQuietly(probe);
        }
    }

    /**
     * 将相对存储 Key 解析为根目录内的绝对路径；任何逃逸根目录的 Key 直接拒绝。
     */
    public Path resolvePath(String storageKey)
    {
        String key = validateKey(storageKey);
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root) || path.equals(root))
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "非法存储键");
        }
        return path;
    }

    public static String validateKey(String storageKey)
    {
        if (storageKey == null || storageKey.isBlank())
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "存储键为空");
        }
        String normalized = storageKey.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.contains(":") || normalized.contains("\0"))
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "非法存储键");
        }
        for (String segment : normalized.split("/"))
        {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment))
            {
                throw new FileException(FileErrorCode.STORAGE_ERROR, "非法存储键");
            }
        }
        if (normalized.length() > 400)
        {
            throw new FileException(FileErrorCode.STORAGE_ERROR, "存储键过长");
        }
        return normalized;
    }

    private static long copy(InputStream inputStream, Path target) throws IOException
    {
        try (InputStream in = inputStream; OutputStream out = Files.newOutputStream(target))
        {
            return in.transferTo(out);
        }
    }

    private static void moveInto(Path source, Path target) throws IOException
    {
        try
        {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (AtomicMoveNotSupportedException e)
        {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteQuietly(Path path)
    {
        if (path == null)
        {
            return;
        }
        try
        {
            Files.deleteIfExists(path);
        }
        catch (IOException ignored)
        {
            // 补偿清理失败由存储对账任务兜底
        }
    }
}
