package com.bory.gad.vehicle.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.domain.VehicleCategory;
import com.bory.gad.vehicle.mapper.VehicleCategoryMapper;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.service.IVehicleCategoryService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 车辆分类实现。
 *
 * <p>四道校验，对应 DDL 里的四个约束，Service 层先拦一次是为了给出人能看懂的报错：
 * <ol>
 *   <li>nature / usage / status 必须在枚举内（DDL CHECK）</li>
 *   <li>trackMileage 与 trackWorkHours 至少一个为 1（DDL CHECK ck_gad_vehicle_category_track）</li>
 *   <li>同公司 categoryCode 唯一（DDL uk_gad_vehicle_category_code）</li>
 *   <li>parentId 指向的分类必须同公司且存在</li>
 * </ol>
 */
@Service
public class VehicleCategoryServiceImpl implements IVehicleCategoryService {

    private static final Logger log = LoggerFactory.getLogger(VehicleCategoryServiceImpl.class);

    private final VehicleCategoryMapper categoryMapper;

    private final VehicleMapper vehicleMapper;

    public VehicleCategoryServiceImpl(VehicleCategoryMapper categoryMapper,
                                         VehicleMapper vehicleMapper) {
        this.categoryMapper = categoryMapper;
        this.vehicleMapper = vehicleMapper;
    }

    @Override
    public List<VehicleCategory> listByCompany(Long companyId, String keyword, String status) {
        assertCompany(companyId);
        return categoryMapper.selectList(Wrappers.<VehicleCategory>lambdaQuery()
                .eq(VehicleCategory::getCompanyId, companyId)
                .eq(status != null && !status.isEmpty(), VehicleCategory::getStatus, status)
                .and(keyword != null && !keyword.isEmpty(), w -> w
                        .like(VehicleCategory::getCategoryCode, keyword)
                        .or().like(VehicleCategory::getCategoryName, keyword))
                .orderByAsc(VehicleCategory::getParentId)
                .orderByAsc(VehicleCategory::getSortOrder));
    }

    @Override
    public List<VehicleCategory> listTree(Long companyId, boolean onlyActive) {
        if (onlyActive) {
            return listByCompany(companyId, null, VehicleConstants.CATEGORY_ACTIVE);
        }
        return listByCompany(companyId, null, null);
    }

    @Override
    public VehicleCategory getInCompany(Long companyId, Long id) {
        assertCompany(companyId);
        VehicleCategory entity = categoryMapper.selectById(id);
        if (entity == null || !companyId.equals(entity.getCompanyId())) {
            throw new ServiceException("车辆分类不存在或不属于当前公司");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveInCompany(VehicleCategory entity) {
        assertCompany(entity.getCompanyId());
        normalize(entity);
        validateEnums(entity);
        if (entity.getParentId() == null) {
            entity.setParentId(0L);
        }
        if (entity.getParentId() != 0L) {
            // 父分类必须同公司存在，且不能是停用状态（在停用分类下挂新分类会让树出现「死枝」
            VehicleCategory parent = getInCompany(entity.getCompanyId(), entity.getParentId());
            if (!VehicleConstants.CATEGORY_ACTIVE.equals(parent.getStatus())) {
                throw new ServiceException("父分类已停用，不能在其下新增分类");
            }
        }
        assertCodeUnique(entity.getCompanyId(), entity.getCategoryCode(), null);
        if (entity.getStatus() == null) {
            entity.setStatus(VehicleConstants.CATEGORY_ACTIVE);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }
        entity.setVersionNo(0);
        entity.setDelFlag("0");
        Long userId = currentUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        categoryMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateInCompany(VehicleCategory entity) {
        assertCompany(entity.getCompanyId());
        if (entity.getId() == null) {
            throw new ServiceException("分类ID不能为空");
        }
        VehicleCategory old = getInCompany(entity.getCompanyId(), entity.getId());
        normalize(entity);
        validateEnums(entity);
        if (entity.getParentId() == null) {
            entity.setParentId(old.getParentId());
        }
        if (entity.getParentId() != 0L) {
            if (entity.getParentId().equals(entity.getId())) {
                throw new ServiceException("分类不能把自己设为父分类");
            }
            getInCompany(entity.getCompanyId(), entity.getParentId());
            assertNoCycle(entity.getId(), entity.getParentId());
        }
        assertCodeUnique(entity.getCompanyId(), entity.getCategoryCode(), entity.getId());

        // 分类停用前，必须先确认它下面没有在用的车辆 —— 否则那些车会「挂在一个不存在的分类下」
        if (VehicleConstants.CATEGORY_DISABLED.equals(entity.getStatus())
                && !VehicleConstants.CATEGORY_DISABLED.equals(old.getStatus())) {
            assertNoVehicleInUse(entity.getCompanyId(), entity.getId());
        }

        // 计量口径不能两个都关掉：一辆车既不按里程也不按工时，就没法触发保养
        if (entity.getTrackMileage() != null && entity.getTrackWorkHours() != null
                && entity.getTrackMileage() == 0 && entity.getTrackWorkHours() == 0) {
            throw new ServiceException("「按里程计量」与「按工时计量」至少开启一项");
        }

        if (entity.getVersionNo() == null) {
            entity.setVersionNo(old.getVersionNo());
        }
        entity.setUpdateBy(currentUserId());
        // 用 version_no 做条件更新，而不是先查后写 —— 后者在并发下会把别人的修改覆盖掉
        int rows = categoryMapper.update(entity, Wrappers.<VehicleCategory>lambdaUpdate()
                .eq(VehicleCategory::getId, entity.getId())
                .eq(VehicleCategory::getCompanyId, entity.getCompanyId())
                .eq(VehicleCategory::getVersionNo, old.getVersionNo())
                .setSql("version_no = version_no + 1"));
        if (rows != 1) {
            throw new ServiceException("分类已被他人修改，请刷新后重试");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeInCompany(Long companyId, Long id) {
        getInCompany(companyId, id);
        Long childCount = categoryMapper.selectCount(Wrappers.<VehicleCategory>lambdaQuery()
                .eq(VehicleCategory::getCompanyId, companyId)
                .eq(VehicleCategory::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new ServiceException("该分类下还有子分类，不能删除");
        }
        Long vehicleCount = vehicleMapper.selectCount(Wrappers.<Vehicle>lambdaQuery()
                .eq(Vehicle::getCompanyId, companyId)
                .eq(Vehicle::getCategoryId, id));
        if (vehicleCount != null && vehicleCount > 0) {
            throw new ServiceException("该分类下已挂 " + vehicleCount + " 台车辆，不能删除；请先调整车辆分类");
        }
        return categoryMapper.deleteById(id) == 1;
    }

    // ------------------------------------------------------------ 内部

    private void assertCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("公司ID不能为空");
        }
    }

    private void normalize(VehicleCategory entity) {
        if (entity.getCategoryCode() != null) {
            entity.setCategoryCode(entity.getCategoryCode().trim());
        }
        if (entity.getCategoryName() != null) {
            entity.setCategoryName(entity.getCategoryName().trim());
        }
    }

    private void validateEnums(VehicleCategory entity) {
        if (!VehicleConstants.NATURES.contains(entity.getVehicleNature())) {
            throw new ServiceException("车辆性质取值非法：" + entity.getVehicleNature());
        }
        if (!VehicleConstants.USAGES.contains(entity.getVehicleUsage())) {
            throw new ServiceException("车辆用途取值非法：" + entity.getVehicleUsage());
        }
        if (entity.getStatus() != null && !VehicleConstants.CATEGORY_STATUSES.contains(entity.getStatus())) {
            throw new ServiceException("分类状态取值非法：" + entity.getStatus());
        }
        int mileage = entity.getTrackMileage() == null ? 0 : entity.getTrackMileage();
        int hours = entity.getTrackWorkHours() == null ? 0 : entity.getTrackWorkHours();
        if (mileage == 0 && hours == 0) {
            throw new ServiceException("「按里程计量」与「按工时计量」至少开启一项");
        }
    }

    private void assertCodeUnique(Long companyId, String code, Long excludeId) {
        if (code == null || code.isEmpty()) {
            throw new ServiceException("分类编码不能为空");
        }
        Long count = categoryMapper.selectCount(Wrappers.<VehicleCategory>lambdaQuery()
                .eq(VehicleCategory::getCompanyId, companyId)
                .eq(VehicleCategory::getCategoryCode, code)
                .ne(excludeId != null, VehicleCategory::getId, excludeId));
        if (count != null && count > 0) {
            throw new ServiceException("分类编码已存在：" + code);
        }
    }

    /** 沿 parentId 向上走，遇到自己就说明成环。 */
    private void assertNoCycle(Long selfId, Long parentId) {
        Map<Long, Long> parentMap = new HashMap<>();
        for (VehicleCategory c : categoryMapper.selectList(Wrappers.<VehicleCategory>lambdaQuery()
                .select(VehicleCategory::getId, VehicleCategory::getParentId))) {
            parentMap.put(c.getId(), c.getParentId());
        }
        Long cursor = parentId;
        int guard = 0;
        while (cursor != null && cursor != 0L) {
            if (cursor.equals(selfId)) {
                throw new ServiceException("父子关系成环：目标父分类是当前分类的子孙");
            }
            cursor = parentMap.get(cursor);
            if (++guard > 64) {
                throw new ServiceException("分类层级异常，疑似数据损坏");
            }
        }
    }

    private void assertNoVehicleInUse(Long companyId, Long categoryId) {
        List<Vehicle> vehicles = vehicleMapper.selectList(Wrappers.<Vehicle>lambdaQuery()
                .eq(Vehicle::getCompanyId, companyId)
                .eq(Vehicle::getCategoryId, categoryId)
                .ne(Vehicle::getVehicleStatus, VehicleConstants.STATUS_SCRAPPED));
        if (!vehicles.isEmpty()) {
            List<String> codes = new ArrayList<>();
            vehicles.stream()
                    .sorted(Comparator.comparing(Vehicle::getVehicleCode,
                            Comparator.nullsLast(String::compareTo)))
                    .limit(5)
                    .forEach(v -> codes.add(v.getVehicleCode()));
            throw new ServiceException("该分类下还有 " + vehicles.size()
                    + " 台未报废车辆（如 " + String.join("、", codes) + "），不能停用");
        }
    }

    private Long currentUserId() {
        try {
            return SecurityUtils.getUserId();
        } catch (Exception ex) {
            // 定时任务 / 数据初始化等无登录上下文场景，审计列留空而不是编一个 0
            log.warn("VehicleCategoryServiceImpl 获取当前登录用户ID失败，按未登录处理", ex);
            return null;
        }
    }
}
