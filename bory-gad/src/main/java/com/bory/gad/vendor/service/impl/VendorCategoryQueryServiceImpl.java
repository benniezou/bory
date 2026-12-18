package com.bory.gad.vendor.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.vendor.constants.VendorCategoryConstants;
import com.bory.gad.vendor.domain.VendorCategory;
import com.bory.gad.vendor.domain.VendorCategoryHistory;
import com.bory.gad.vendor.gateway.DataPermissionGateway;
import com.bory.gad.vendor.mapper.VendorCategoryHistoryMapper;
import com.bory.gad.vendor.mapper.VendorCategoryMapper;
import com.bory.gad.vendor.service.IVendorCategoryQueryService;
import com.bory.gad.vendor.service.VendorCategoryReferenceChecker;
import com.bory.gad.vendor.service.VendorDataScope;
import com.bory.gad.vendor.vo.VendorCategoryHistoryVO;
import com.bory.gad.vendor.vo.VendorCategoryReferenceVO;
import com.bory.gad.vendor.vo.VendorCategoryTreeVO;
import com.bory.gad.vendor.vo.VendorCategoryVO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 分类只读实现。
 *
 * <p>三件事必须一起做对，否则分类树不是「树」而是「一堆行」：
 * <ol>
 *   <li><b>一次查全</b>：`selectTreeNodes` 一次取回本公司 + 集团级节点，按层级排序；</li>
 *   <li><b>内存组装</b>：绝不按节点逐个查父（5 级 200 节点 = 200 次 SQL）；</li>
 *   <li><b>环检测</b>：脏数据里的 A→B→A 会让递归永不结束，这里显式检测并报错，
 *       而不是让请求线程栈溢出。</li>
 * </ol>
 */
@Service
public class VendorCategoryQueryServiceImpl implements IVendorCategoryQueryService {

    private static final Logger log = LoggerFactory.getLogger(VendorCategoryQueryServiceImpl.class);

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private final VendorCategoryMapper categoryMapper;

    private final VendorCategoryReferenceChecker referenceChecker;

    private final VendorCategoryHistoryMapper historyMapper;

    private final ObjectProvider<DataPermissionGateway> dataPermissionProvider;

    public VendorCategoryQueryServiceImpl(
            VendorCategoryMapper categoryMapper,
            VendorCategoryReferenceChecker referenceChecker,
            VendorCategoryHistoryMapper historyMapper,
            ObjectProvider<DataPermissionGateway> dataPermissionProvider) {
        this.categoryMapper = categoryMapper;
        this.referenceChecker = referenceChecker;
        this.historyMapper = historyMapper;
        this.dataPermissionProvider = dataPermissionProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorCategoryTreeVO> listTree(Long companyId, boolean onlyEnabled) {
        Long scopeCompanyId = requireCompanyInScope(companyId);
        List<VendorCategory> nodes =
                categoryMapper.selectTreeNodes(scopeCompanyId, onlyEnabled);
        return assembleTree(nodes == null ? Collections.<VendorCategory>emptyList() : nodes,
                scopeCompanyId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorCategoryVO> listFlat(Long companyId, boolean onlyEnabled) {
        Long scopeCompanyId = requireCompanyInScope(companyId);
        List<VendorCategory> nodes =
                categoryMapper.selectTreeNodes(scopeCompanyId, onlyEnabled);
        List<VendorCategoryVO> result = new ArrayList<VendorCategoryVO>();
        if (nodes != null) {
            for (VendorCategory node : nodes) {
                result.add(toVO(node));
            }
        }
        return result;
    }

    @Override
    public VendorCategoryVO getVisible(Long companyId, Long id) {
        Long scopeCompanyId = requireCompanyInScope(companyId);
        if (id == null) {
            throw new ServiceException("分类ID不能为空");
        }
        VendorCategory entity = categoryMapper.selectVisibleById(scopeCompanyId, id);
        if (entity == null) {
            throw new ServiceException("分类不存在、已删除或不属于当前公司");
        }
        return toVO(entity);
    }

    @Override
    public VendorCategoryReferenceVO getReferences(Long companyId, Long id) {
        Long scopeCompanyId = requireCompanyInScope(companyId);
        if (id == null) {
            throw new ServiceException("分类ID不能为空");
        }
        VendorCategory entity = categoryMapper.selectVisibleById(scopeCompanyId, id);
        if (entity == null) {
            throw new ServiceException("分类不存在、已删除或不属于当前公司");
        }
        VendorCategoryReferenceVO vo = referenceChecker.check(id);
        vo.setCategoryName(entity.getCategoryName());
        return vo;
    }

    @Override
    public List<VendorCategoryHistoryVO> listHistory(Long companyId, Long id, Integer limit) {
        Long scopeCompanyId = requireCompanyInScope(companyId);
        if (id == null) {
            throw new ServiceException("分类ID不能为空");
        }
        // 先确认这个分类对当前公司可见：历史里含名称与路径，等于一份分类变更记录，
        // 不能因为「只知道一个 ID」就读到别家公司的字典变更史
        VendorCategory entity = categoryMapper.selectVisibleById(scopeCompanyId, id);
        if (entity == null) {
            throw new ServiceException("分类不存在、已删除或不属于当前公司");
        }
        int safeLimit = limit == null ? 20 : limit;
        if (safeLimit < 1) {
            safeLimit = 1;
        }
        if (safeLimit > VendorCategoryConstants.HISTORY_MAX_PAGE_SIZE) {
            safeLimit = VendorCategoryConstants.HISTORY_MAX_PAGE_SIZE;
        }
        List<VendorCategoryHistory> rows =
                historyMapper.selectByCategoryId(id, safeLimit);
        List<VendorCategoryHistoryVO> result = new ArrayList<VendorCategoryHistoryVO>();
        if (rows == null) {
            return result;
        }
        for (VendorCategoryHistory row : rows) {
            result.add(toHistoryVO(row));
        }
        return result;
    }

    // ------------------------------------------------------------ 组装

    /**
     * 一次遍历建索引，第二次遍历挂父子，第三次遍历检环。
     *
     * <p>父节点缺失时**挂到根**并保留原 parentId：脏数据（父被删/父不属于可见范围）
     * 不应该让整棵树 500，用户需要看到「这个节点有问题」而不是一片空白。
     */
    private List<VendorCategoryTreeVO> assembleTree(List<VendorCategory> nodes,
                                                             Long currentCompanyId) {
        Map<Long, VendorCategoryTreeVO> index =
                new HashMap<Long, VendorCategoryTreeVO>();
        Map<Long, Long> parentOf = new HashMap<Long, Long>();
        List<VendorCategoryTreeVO> roots = new ArrayList<VendorCategoryTreeVO>();

        for (VendorCategory node : nodes) {
            VendorCategoryTreeVO vo = toTreeVO(node, currentCompanyId);
            index.put(node.getId(), vo);
            parentOf.put(node.getId(), node.getParentId());
        }

        for (VendorCategory node : nodes) {
            VendorCategoryTreeVO current = index.get(node.getId());
            Long parentId = node.getParentId();
            VendorCategoryTreeVO parent = parentId == null ? null : index.get(parentId);
            if (parent == null) {
                roots.add(current);
            } else {
                parent.getChildren().add(current);
            }
        }

        assertNoCycle(parentOf);
        return roots;
    }

    /**
     * 环检测：沿 parentId 上溯，步数超过节点总数即判定为环。
     *
     * <p>用「步数上限」而不是集合判重，是因为环不一定包含起点
     * （A→B→C→B 时从 A 出发判重需要额外逻辑）；步数上限对任何环都成立。
     */
    private void assertNoCycle(Map<Long, Long> parentOf) {
        int limit = parentOf.size() + 1;
        for (Map.Entry<Long, Long> entry : parentOf.entrySet()) {
            Set<Long> visited = new HashSet<Long>();
            Long cursor = entry.getKey();
            int steps = 0;
            while (cursor != null) {
                if (!visited.add(cursor) || ++steps > limit) {
                    throw new ServiceException("分类树存在循环引用，节点ID=" + entry.getKey()
                            + "，请联系管理员修复数据");
                }
                cursor = parentOf.get(cursor);
            }
        }
    }

    // ------------------------------------------------------------ 权限

    /**
     * 公司必须落在当前用户的数据权限范围内。
     *
     * <p>与主档查询同口径：网关缺失时只认显式传入的那一个公司，绝不放大；
     * 传空则拒绝——分类树没有「全集团所有公司」这种视图。
     */
    private Long requireCompanyInScope(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("公司ID不能为空");
        }
        DataPermissionGateway gateway = dataPermissionProvider.getIfAvailable();
        if (gateway == null) {
            return companyId;
        }
        VendorDataScope scope = gateway.getDataScope(currentUserId());
        if (scope == null) {
            throw new ServiceException("数据权限服务未返回公司范围，拒绝访问");
        }
        if (!scope.isAllCompanies() && !scope.getAllowedCompanyIds().contains(companyId)) {
            throw new ServiceException("无权访问该公司分类");
        }
        return companyId;
    }

    // ------------------------------------------------------------ 映射

    private VendorCategoryTreeVO toTreeVO(VendorCategory entity,
                                                   Long currentCompanyId) {
        VendorCategoryTreeVO vo = new VendorCategoryTreeVO();
        vo.setId(idToString(entity.getId()));
        vo.setCategoryCode(entity.getCategoryCode());
        vo.setCategoryName(entity.getCategoryName());
        vo.setParentId(idToString(entity.getParentId()));
        vo.setScopeType(VendorCategoryConstants.scopeOf(entity.getCompanyId()));
        vo.setCompanyId(idToString(entity.getCompanyId()));
        vo.setEnabled(entity.getEnabled());
        vo.setCategoryLevel(entity.getCategoryLevel());
        vo.setSortOrder(entity.getSortOrder());
        // 只表示「本公司可管理」，是否真有权限由按钮权限码决定，不在这里假装已授权
        vo.setManageable(entity.getCompanyId() != null
                && entity.getCompanyId().equals(currentCompanyId));
        return vo;
    }

    private VendorCategoryVO toVO(VendorCategory entity) {
        VendorCategoryVO vo = new VendorCategoryVO();
        vo.setId(idToString(entity.getId()));
        vo.setCategoryCode(entity.getCategoryCode());
        vo.setCategoryName(entity.getCategoryName());
        vo.setParentId(idToString(entity.getParentId()));
        vo.setScopeType(VendorCategoryConstants.scopeOf(entity.getCompanyId()));
        vo.setCompanyId(idToString(entity.getCompanyId()));
        vo.setCategoryPath(entity.getCategoryPath());
        vo.setCategoryLevel(entity.getCategoryLevel());
        vo.setSortOrder(entity.getSortOrder());
        vo.setEnabled(entity.getEnabled());
        vo.setEnabledDescription(
                VendorCategoryConstants.enabledDescription(entity.getEnabled()));
        vo.setDescription(entity.getDescription());
        vo.setVersion(entity.getVersionNo());
        vo.setCreatedAt(formatDateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(formatDateTime(entity.getUpdatedAt()));
        return vo;
    }

    // ------------------------------------------------------------ 基础

    private VendorCategoryHistoryVO toHistoryVO(VendorCategoryHistory entity) {
        VendorCategoryHistoryVO vo = new VendorCategoryHistoryVO();
        vo.setId(idToString(entity.getId()));
        vo.setCategoryId(idToString(entity.getCategoryId()));
        vo.setOperationCode(entity.getOperationCode());
        vo.setOperationDescription(entity.getOperationDescription());
        vo.setBeforeSnapshot(entity.getBeforeSnapshot());
        vo.setAfterSnapshot(entity.getAfterSnapshot());
        vo.setReason(entity.getReason());
        vo.setOperatorId(idToString(entity.getOperatorId()));
        vo.setOperatorNameSnapshot(entity.getOperatorNameSnapshot());
        vo.setOperatedAt(formatDateTime(entity.getOperatedAt()));
        return vo;
    }

    private Long currentUserId() {
        try {
            return SecurityUtils.getUserId();
        } catch (Exception ex) {
            log.warn("VendorCategoryQueryServiceImpl 获取当前登录用户ID失败，按未登录处理", ex);
            return null;
        }
    }

    private String idToString(Long id) {
        return id == null ? null : id.toString();
    }

    private String formatDateTime(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZone(ZoneId.systemDefault()).format(DATE_TIME_FORMATTER);
    }
}
