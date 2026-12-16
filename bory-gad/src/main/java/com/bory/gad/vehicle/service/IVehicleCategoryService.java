package com.bory.gad.vehicle.service;

import com.bory.gad.vehicle.domain.VehicleCategory;

import java.util.List;

/**
 * 车辆分类服务。
 *
 * <p>公司隔离在 Service 层强制（AC-GAD-03：跨公司默认拒绝），不依赖 Controller 传参自觉。
 */
public interface IVehicleCategoryService {

    /** 平铺列表，按 parentId + sortOrder 排序。 */
    List<VehicleCategory> listByCompany(Long companyId, String keyword, String status);

    /** 树形（前端 el-tree 用），parentId = 0 为根。 */
    List<VehicleCategory> listTree(Long companyId, boolean onlyActive);

    /** 按 ID 取，且必须属于该公司。 */
    VehicleCategory getInCompany(Long companyId, Long id);

    /** 新增。返回主键。 */
    Long saveInCompany(VehicleCategory entity);

    /** 修改。versionNo 参与乐观锁，不匹配直接拒绝。 */
    boolean updateInCompany(VehicleCategory entity);

    /** 逻辑删除。有子分类或已挂车辆时拒绝。 */
    boolean removeInCompany(Long companyId, Long id);
}
