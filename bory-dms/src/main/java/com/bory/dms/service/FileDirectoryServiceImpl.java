package com.bory.dms.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.DirectoryCreateRequest;
import com.bory.dms.domain.dto.DirectoryMoveRequest;
import com.bory.dms.domain.dto.DirectoryStatusRequest;
import com.bory.dms.domain.dto.DirectoryUpdateRequest;
import com.bory.dms.domain.entity.SysFileDirectory;
import com.bory.dms.domain.enums.FileDirectoryStatus;
import com.bory.dms.domain.enums.FileDirectoryType;
import com.bory.dms.domain.vo.FileDirectoryVO;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileDirectoryMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 公司级文件目录树服务（方案 C）：SYSTEM / BUSINESS / CUSTOM 三类目录统一维护。
 */
@Service
public class FileDirectoryServiceImpl implements FileDirectoryService
{
    public static final String CODE_ROOT = "SYS_ROOT";

    private static final long ROOT_PARENT_ID = 0L;

    private static final int MAX_ANCESTORS_LENGTH = 2000;

    private static final int MAX_NAME_LENGTH = 128;

    private static final int MAX_REMARK_LENGTH = 500;

    private static final String DEL_FLAG_NORMAL = "0";

    private static final String DEL_FLAG_DELETED = "2";

    private static final String ROOT_NAME = "公司文件中心";

    private static final String ROOT_REMARK = "系统默认公司文件根目录";

    private static final List<DefaultDirectory> DEFAULT_CHILDREN = List.of(
            new DefaultDirectory("SYS_BASE_ARCHIVE", "基础档案", FileDirectoryType.SYSTEM, 2, "基础档案资料归档"),
            new DefaultDirectory("SYS_HR", "人力资源", FileDirectoryType.BUSINESS, 3, "人力资源业务归档"),
            new DefaultDirectory("SYS_ADMIN", "行政管理", FileDirectoryType.BUSINESS, 4, "行政管理业务归档"),
            new DefaultDirectory("SYS_PURCHASE", "采购管理", FileDirectoryType.BUSINESS, 5, "采购管理业务归档"),
            new DefaultDirectory("SYS_PRODUCTION", "生产管理", FileDirectoryType.BUSINESS, 6, "生产管理业务归档"),
            new DefaultDirectory("SYS_QUALITY", "质量管理", FileDirectoryType.BUSINESS, 7, "质量管理业务归档"),
            new DefaultDirectory("SYS_TEMP", "临时文件", FileDirectoryType.SYSTEM, 8, "临时及未分类文件"));

    private static final Comparator<FileDirectoryVO> NODE_ORDER = Comparator
            .comparing((FileDirectoryVO vo) -> vo.getSortOrder() == null ? Integer.MAX_VALUE : vo.getSortOrder())
            .thenComparing(vo -> vo.getId() == null ? Long.MAX_VALUE : vo.getId());

    private final FileProperties properties;

    private final FileOperatorProvider operatorProvider;

    private final SysFileDirectoryMapper directoryMapper;

    private final SysFileMapper fileMapper;

    public FileDirectoryServiceImpl(FileProperties properties, FileOperatorProvider operatorProvider,
            SysFileDirectoryMapper directoryMapper, SysFileMapper fileMapper)
    {
        this.properties = properties;
        this.operatorProvider = operatorProvider;
        this.directoryMapper = directoryMapper;
        this.fileMapper = fileMapper;
    }

    @Override
    public List<FileDirectoryVO> tree(boolean includeDisabled)
    {
        Long companyId = properties.getCompanyId();
        ensureDefaultDirectories(companyId);
        List<SysFileDirectory> rows = directoryMapper.selectActiveByCompanyWithFileCount(companyId);
        Map<Long, List<FileDirectoryVO>> childrenByParent = new HashMap<>();
        List<FileDirectoryVO> roots = new ArrayList<>();
        for (SysFileDirectory row : rows)
        {
            FileDirectoryVO vo = toVO(row);
            Long parentId = row.getParentId() == null ? ROOT_PARENT_ID : row.getParentId();
            if (parentId == ROOT_PARENT_ID)
            {
                roots.add(vo);
            }
            else
            {
                childrenByParent.computeIfAbsent(parentId, key -> new ArrayList<>()).add(vo);
            }
        }
        return buildTreeNodes(roots, childrenByParent, includeDisabled, true);
    }

    @Override
    public FileDirectoryVO detail(Long directoryId)
    {
        Long companyId = properties.getCompanyId();
        SysFileDirectory dir = directoryMapper.selectActiveByIdWithFileCount(directoryId, companyId);
        if (dir == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND);
        }
        FileDirectoryVO vo = toVO(dir);
        vo.setUploadable(isUploadable(companyId, dir));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileDirectoryVO create(DirectoryCreateRequest request)
    {
        if (request == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录参数不能为空");
        }
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        ensureDefaultDirectories(companyId);
        String name = normalizeName(request.getDirectoryName());
        String type = normalizeCreateType(request.getDirectoryType());
        if (!FileDirectoryType.CUSTOM.name().equals(type) && !operator.isAdmin())
        {
            throw new FileException(FileErrorCode.DIRECTORY_TYPE_NOT_ALLOWED, "仅管理员可创建系统目录或业务目录");
        }
        SysFileDirectory parent = resolveParent(companyId, request.getParentId(), false);
        assertUniqueSiblingName(companyId, parent.getId(), name, -1L);
        Date now = new Date();
        String operatorName = operatorName(operator);
        long id = IdWorker.getId();
        SysFileDirectory dir = new SysFileDirectory();
        dir.setId(id);
        dir.setCompanyId(companyId);
        dir.setParentId(parent.getId());
        dir.setAncestors(buildChildAncestors(parent));
        checkAncestorsLength(dir.getAncestors());
        dir.setDirectoryCode("DIR" + id);
        dir.setDirectoryName(name);
        dir.setDirectoryType(type);
        dir.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        dir.setStatus(FileDirectoryStatus.ENABLED.name());
        dir.setRemark(normalizeRemark(request.getRemark()));
        dir.setCreateBy(operatorName);
        dir.setCreateTime(now);
        dir.setUpdateBy(operatorName);
        dir.setUpdateTime(now);
        dir.setDelFlag(DEL_FLAG_NORMAL);
        directoryMapper.insert(dir);
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileDirectoryVO update(Long directoryId, DirectoryUpdateRequest request)
    {
        if (request == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录参数不能为空");
        }
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        SysFileDirectory dir = requireActiveForUpdate(companyId, directoryId);
        requireManageAccess(dir, operator, "修改");
        String name = request.getDirectoryName() == null ? dir.getDirectoryName()
                : normalizeName(request.getDirectoryName());
        if (!name.equals(dir.getDirectoryName()))
        {
            assertUniqueSiblingName(companyId, dir.getParentId(), name, dir.getId());
        }
        Integer sortOrder = request.getSortOrder() == null
                ? (dir.getSortOrder() == null ? 0 : dir.getSortOrder())
                : request.getSortOrder();
        String remark = request.getRemark() == null ? dir.getRemark() : normalizeRemark(request.getRemark());
        Date now = new Date();
        directoryMapper.update(null, new LambdaUpdateWrapper<SysFileDirectory>()
                .eq(SysFileDirectory::getId, dir.getId())
                .eq(SysFileDirectory::getCompanyId, companyId)
                .eq(SysFileDirectory::getDelFlag, DEL_FLAG_NORMAL)
                .set(SysFileDirectory::getDirectoryName, name)
                .set(SysFileDirectory::getSortOrder, sortOrder)
                .set(SysFileDirectory::getRemark, remark)
                .set(SysFileDirectory::getUpdateBy, operatorName(operator))
                .set(SysFileDirectory::getUpdateTime, now));
        return detail(dir.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(Long directoryId, DirectoryMoveRequest request)
    {
        if (request == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "移动目标不能为空");
        }
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        SysFileDirectory dir = requireActiveForUpdate(companyId, directoryId);
        if (FileDirectoryType.SYSTEM.name().equals(dir.getDirectoryType()) || isRoot(dir))
        {
            throw new FileException(FileErrorCode.DIRECTORY_PROTECTED, "系统目录不允许移动");
        }
        requireManageAccess(dir, operator, "移动");
        SysFileDirectory newParent = resolveParent(companyId, request.getParentId(), true);
        if (newParent.getId().equals(dir.getId()))
        {
            throw new FileException(FileErrorCode.DIRECTORY_MOVE_INVALID, "不能将目录移动到自身下");
        }
        if (ancestorsContain(newParent, dir.getId()))
        {
            throw new FileException(FileErrorCode.DIRECTORY_MOVE_INVALID, "不能将目录移动到自身的子目录下");
        }
        assertUploadable(companyId, newParent);
        if (Objects.equals(dir.getParentId(), newParent.getId()))
        {
            return;
        }
        assertUniqueSiblingName(companyId, newParent.getId(), dir.getDirectoryName(), dir.getId());
        String oldSelfPath = selfPath(dir);
        String newAncestors = buildChildAncestors(newParent);
        checkAncestorsLength(newAncestors);
        String newSelfPath = newAncestors + "," + dir.getId();
        long maxDescendantLength = directoryMapper.maxDescendantAncestorsLength(companyId, dir.getId());
        if (maxDescendantLength > 0
                && newSelfPath.length() + (maxDescendantLength - oldSelfPath.length()) > MAX_ANCESTORS_LENGTH)
        {
            throw new FileException(FileErrorCode.DIRECTORY_DEPTH_EXCEEDED);
        }
        Date now = new Date();
        String operatorName = operatorName(operator);
        int updated = directoryMapper.updateParentAndAncestors(dir.getId(), companyId, newParent.getId(), newAncestors,
                operatorName, now);
        if (updated != 1)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND);
        }
        directoryMapper.updateDescendantAncestors(companyId, dir.getId(), oldSelfPath, newSelfPath, operatorName, now);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileDirectoryVO changeStatus(Long directoryId, DirectoryStatusRequest request)
    {
        if (request == null)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录状态不能为空");
        }
        String targetStatus = normalizeStatus(request.getStatus());
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        SysFileDirectory dir = requireActiveForUpdate(companyId, directoryId);
        requireManageAccess(dir, operator, "变更状态");
        if (FileDirectoryStatus.DISABLED.name().equals(targetStatus) && isRoot(dir))
        {
            throw new FileException(FileErrorCode.DIRECTORY_PROTECTED, "默认根目录不允许禁用");
        }
        Date now = new Date();
        directoryMapper.update(null, new LambdaUpdateWrapper<SysFileDirectory>()
                .eq(SysFileDirectory::getId, dir.getId())
                .eq(SysFileDirectory::getCompanyId, companyId)
                .eq(SysFileDirectory::getDelFlag, DEL_FLAG_NORMAL)
                .set(SysFileDirectory::getStatus, targetStatus)
                .set(SysFileDirectory::getUpdateBy, operatorName(operator))
                .set(SysFileDirectory::getUpdateTime, now));
        return detail(dir.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long directoryId)
    {
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        SysFileDirectory dir = requireActiveForUpdate(companyId, directoryId);
        if (FileDirectoryType.SYSTEM.name().equals(dir.getDirectoryType()) || isRoot(dir))
        {
            throw new FileException(FileErrorCode.DIRECTORY_PROTECTED, "系统目录不允许删除");
        }
        if (FileDirectoryType.BUSINESS.name().equals(dir.getDirectoryType()) && !operator.isAdmin())
        {
            throw new FileException(FileErrorCode.DIRECTORY_TYPE_NOT_ALLOWED, "仅管理员可删除业务目录");
        }
        int childCount = directoryMapper.countActiveChildren(companyId, dir.getId());
        if (childCount > 0)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_EMPTY, "目录存在子目录，请先迁移或删除子目录");
        }
        long fileCount = fileMapper.countLiveByDirectory(companyId, dir.getId());
        if (fileCount > 0)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_EMPTY, "目录存在文件，请先迁移或清理文件");
        }
        Date now = new Date();
        directoryMapper.update(null, new LambdaUpdateWrapper<SysFileDirectory>()
                .eq(SysFileDirectory::getId, dir.getId())
                .eq(SysFileDirectory::getCompanyId, companyId)
                .eq(SysFileDirectory::getDelFlag, DEL_FLAG_NORMAL)
                .set(SysFileDirectory::getDelFlag, DEL_FLAG_DELETED)
                .set(SysFileDirectory::getUpdateBy, operatorName(operator))
                .set(SysFileDirectory::getUpdateTime, now));
    }

    @Override
    public void ensureDefaultDirectories(Long companyId)
    {
        if (companyId == null)
        {
            return;
        }
        SysFileDirectory root = directoryMapper.selectActiveByCode(companyId, CODE_ROOT);
        if (root == null)
        {
            root = buildDefaultDirectory(companyId, ROOT_PARENT_ID, "0", CODE_ROOT, ROOT_NAME,
                    FileDirectoryType.SYSTEM, 1, ROOT_REMARK);
            try
            {
                directoryMapper.insert(root);
            }
            catch (DuplicateKeyException race)
            {
                root = directoryMapper.selectActiveByCode(companyId, CODE_ROOT);
            }
            if (root == null)
            {
                root = directoryMapper.selectActiveByCode(companyId, CODE_ROOT);
            }
        }
        if (root == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND, "默认目录初始化失败");
        }
        for (DefaultDirectory item : DEFAULT_CHILDREN)
        {
            if (directoryMapper.selectActiveByCode(companyId, item.code()) != null)
            {
                continue;
            }
            SysFileDirectory child = buildDefaultDirectory(companyId, root.getId(), buildChildAncestors(root),
                    item.code(), item.name(), item.type(), item.sortOrder(), item.remark());
            try
            {
                directoryMapper.insert(child);
            }
            catch (DuplicateKeyException ignored)
            {
                // 并发初始化时由其他请求完成写入
            }
        }
    }

    @Override
    public SysFileDirectory getDefaultDirectory(Long companyId)
    {
        if (companyId == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND, "未配置所属公司");
        }
        ensureDefaultDirectories(companyId);
        SysFileDirectory root = directoryMapper.selectActiveByCode(companyId, CODE_ROOT);
        if (root == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND, "默认目录不存在");
        }
        assertUploadable(companyId, root);
        return root;
    }

    @Override
    public SysFileDirectory requireUploadableDirectory(Long companyId, Long directoryId)
    {
        if (directoryId == null)
        {
            return getDefaultDirectory(companyId);
        }
        SysFileDirectory dir = directoryMapper.selectActiveByIdAndCompany(directoryId, companyId);
        if (dir == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND);
        }
        assertUploadable(companyId, dir);
        return dir;
    }

    @Override
    public SysFileDirectory resolveDirectoryForUpload(Long companyId, Long directoryId)
    {
        if (directoryId == null)
        {
            return getDefaultDirectory(companyId);
        }
        return requireUploadableDirectory(companyId, directoryId);
    }

    private List<FileDirectoryVO> buildTreeNodes(List<FileDirectoryVO> nodes,
            Map<Long, List<FileDirectoryVO>> childrenByParent, boolean includeDisabled, boolean parentUploadable)
    {
        List<FileDirectoryVO> sorted = new ArrayList<>(nodes);
        sorted.sort(NODE_ORDER);
        List<FileDirectoryVO> result = new ArrayList<>();
        for (FileDirectoryVO node : sorted)
        {
            boolean uploadable = parentUploadable && FileDirectoryStatus.ENABLED.name().equals(node.getStatus());
            node.setUploadable(uploadable);
            List<FileDirectoryVO> childNodes = childrenByParent.get(node.getId());
            List<FileDirectoryVO> includedChildren = childNodes == null ? new ArrayList<>()
                    : buildTreeNodes(childNodes, childrenByParent, includeDisabled, uploadable);
            node.setChildren(includedChildren);
            if (includeDisabled || uploadable)
            {
                result.add(node);
            }
        }
        return result;
    }

    private SysFileDirectory resolveParent(Long companyId, Long parentId, boolean forUpdate)
    {
        if (parentId == null || parentId == ROOT_PARENT_ID)
        {
            SysFileDirectory root = directoryMapper.selectActiveByCode(companyId, CODE_ROOT);
            if (root == null)
            {
                ensureDefaultDirectories(companyId);
                root = directoryMapper.selectActiveByCode(companyId, CODE_ROOT);
            }
            if (root == null)
            {
                throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND, "根目录不存在");
            }
            if (forUpdate)
            {
                SysFileDirectory locked = directoryMapper.selectActiveForUpdate(root.getId(), companyId);
                if (locked == null)
                {
                    throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND, "根目录不存在");
                }
                return locked;
            }
            return root;
        }
        SysFileDirectory parent = forUpdate ? directoryMapper.selectActiveForUpdate(parentId, companyId)
                : directoryMapper.selectActiveByIdAndCompany(parentId, companyId);
        if (parent == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND,
                    forUpdate ? "目标父目录不存在" : "父目录不存在");
        }
        return parent;
    }

    private SysFileDirectory requireActiveForUpdate(Long companyId, Long directoryId)
    {
        if (directoryId == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND);
        }
        SysFileDirectory dir = directoryMapper.selectActiveForUpdate(directoryId, companyId);
        if (dir == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND);
        }
        return dir;
    }

    private void requireManageAccess(SysFileDirectory dir, FileOperator operator, String action)
    {
        if (FileDirectoryType.CUSTOM.name().equals(dir.getDirectoryType()))
        {
            return;
        }
        if (!operator.isAdmin())
        {
            throw new FileException(FileErrorCode.DIRECTORY_TYPE_NOT_ALLOWED, "无权" + action + "该类型目录");
        }
    }

    private void assertUploadable(Long companyId, SysFileDirectory dir)
    {
        if (!FileDirectoryStatus.ENABLED.name().equals(dir.getStatus()))
        {
            throw new FileException(FileErrorCode.DIRECTORY_DISABLED,
                    "目录【" + dir.getDirectoryName() + "】已禁用，禁止上传文件");
        }
        String ancestors = dir.getAncestors();
        if (ancestors == null || ancestors.isBlank())
        {
            return;
        }
        for (String token : ancestors.split(","))
        {
            String part = token.trim();
            if (part.isEmpty() || "0".equals(part))
            {
                continue;
            }
            Long ancestorId = parseId(part);
            if (ancestorId == null)
            {
                throw new FileException(FileErrorCode.DIRECTORY_DISABLED, "目录层级数据异常，禁止上传文件");
            }
            SysFileDirectory parent = directoryMapper.selectActiveByIdAndCompany(ancestorId, companyId);
            if (parent == null)
            {
                throw new FileException(FileErrorCode.DIRECTORY_DISABLED, "上级目录不存在或已删除，禁止上传文件");
            }
            if (!FileDirectoryStatus.ENABLED.name().equals(parent.getStatus()))
            {
                throw new FileException(FileErrorCode.DIRECTORY_DISABLED,
                        "上级目录【" + parent.getDirectoryName() + "】已禁用，禁止上传文件");
            }
        }
    }

    private boolean isUploadable(Long companyId, SysFileDirectory dir)
    {
        try
        {
            assertUploadable(companyId, dir);
            return true;
        }
        catch (FileException e)
        {
            return false;
        }
    }

    private boolean ancestorsContain(SysFileDirectory dir, Long targetId)
    {
        if (dir == null || dir.getAncestors() == null || dir.getAncestors().isBlank())
        {
            return false;
        }
        for (String token : dir.getAncestors().split(","))
        {
            Long id = parseId(token.trim());
            if (id != null && id.equals(targetId))
            {
                return true;
            }
        }
        return false;
    }

    private void assertUniqueSiblingName(Long companyId, Long parentId, String name, Long excludeId)
    {
        long exclude = excludeId == null ? -1L : excludeId;
        if (directoryMapper.countSiblingName(companyId, parentId == null ? ROOT_PARENT_ID : parentId, name,
                exclude) > 0)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NAME_DUPLICATE);
        }
    }

    private String buildChildAncestors(SysFileDirectory parent)
    {
        if (parent == null)
        {
            throw new FileException(FileErrorCode.DIRECTORY_NOT_FOUND, "父目录不存在");
        }
        String parentAncestors = parent.getAncestors();
        if (parentAncestors == null || parentAncestors.isBlank())
        {
            parentAncestors = "0";
        }
        return parentAncestors + "," + parent.getId();
    }

    private String selfPath(SysFileDirectory dir)
    {
        String ancestors = dir.getAncestors();
        if (ancestors == null || ancestors.isBlank())
        {
            ancestors = "0";
        }
        return ancestors + "," + dir.getId();
    }

    private void checkAncestorsLength(String ancestors)
    {
        if (ancestors != null && ancestors.length() > MAX_ANCESTORS_LENGTH)
        {
            throw new FileException(FileErrorCode.DIRECTORY_DEPTH_EXCEEDED);
        }
    }

    private String normalizeName(String raw)
    {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty())
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录名称不能为空");
        }
        if (name.length() > MAX_NAME_LENGTH)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        return name;
    }

    private String normalizeRemark(String raw)
    {
        if (raw == null)
        {
            return null;
        }
        String remark = raw.trim();
        if (remark.isEmpty())
        {
            return null;
        }
        if (remark.length() > MAX_REMARK_LENGTH)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "备注不能超过 " + MAX_REMARK_LENGTH + " 个字符");
        }
        return remark;
    }

    private String normalizeCreateType(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            return FileDirectoryType.CUSTOM.name();
        }
        String type = raw.trim().toUpperCase();
        try
        {
            return FileDirectoryType.valueOf(type).name();
        }
        catch (IllegalArgumentException e)
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录类型不合法");
        }
    }

    private String normalizeStatus(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录状态不能为空");
        }
        String status = raw.trim().toUpperCase();
        if (!FileDirectoryStatus.ENABLED.name().equals(status)
                && !FileDirectoryStatus.DISABLED.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_VALIDATION_FAILED, "目录状态不合法");
        }
        return status;
    }

    private SysFileDirectory buildDefaultDirectory(Long companyId, Long parentId, String ancestors, String code,
            String name, FileDirectoryType type, int sortOrder, String remark)
    {
        Date now = new Date();
        SysFileDirectory dir = new SysFileDirectory();
        dir.setId(IdWorker.getId());
        dir.setCompanyId(companyId);
        dir.setParentId(parentId);
        dir.setAncestors(ancestors);
        dir.setDirectoryCode(code);
        dir.setDirectoryName(name);
        dir.setDirectoryType(type.name());
        dir.setSortOrder(sortOrder);
        dir.setStatus(FileDirectoryStatus.ENABLED.name());
        dir.setRemark(remark);
        dir.setCreateBy("system");
        dir.setCreateTime(now);
        dir.setUpdateBy("system");
        dir.setUpdateTime(now);
        dir.setDelFlag(DEL_FLAG_NORMAL);
        return dir;
    }

    private String operatorName(FileOperator operator)
    {
        if (operator == null)
        {
            return null;
        }
        String username = operator.getUsername();
        if (username != null && !username.isBlank())
        {
            return username;
        }
        return operator.getUserId() == null ? null : String.valueOf(operator.getUserId());
    }

    private boolean isRoot(SysFileDirectory dir)
    {
        return CODE_ROOT.equals(dir.getDirectoryCode());
    }

    private Long parseId(String value)
    {
        if (value == null || value.isEmpty())
        {
            return null;
        }
        try
        {
            return Long.parseLong(value);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    private FileDirectoryVO toVO(SysFileDirectory dir)
    {
        FileDirectoryVO vo = new FileDirectoryVO();
        vo.setId(dir.getId());
        vo.setParentId(dir.getParentId());
        vo.setAncestors(dir.getAncestors());
        vo.setDirectoryCode(dir.getDirectoryCode());
        vo.setDirectoryName(dir.getDirectoryName());
        vo.setDirectoryType(dir.getDirectoryType());
        vo.setSortOrder(dir.getSortOrder());
        vo.setStatus(dir.getStatus());
        vo.setRemark(dir.getRemark());
        vo.setCompanyId(dir.getCompanyId());
        vo.setCreateBy(dir.getCreateBy());
        vo.setCreateTime(dir.getCreateTime());
        vo.setUpdateBy(dir.getUpdateBy());
        vo.setUpdateTime(dir.getUpdateTime());
        vo.setFileCount(dir.getFileCount() == null ? 0L : dir.getFileCount());
        vo.setDefaultDirectory(isRoot(dir));
        vo.setProtectedDirectory(FileDirectoryType.SYSTEM.name().equals(dir.getDirectoryType()));
        vo.setUploadable(FileDirectoryStatus.ENABLED.name().equals(dir.getStatus()));
        vo.setChildren(new ArrayList<>());
        return vo;
    }

    private record DefaultDirectory(String code, String name, FileDirectoryType type, int sortOrder, String remark)
    {
    }
}
