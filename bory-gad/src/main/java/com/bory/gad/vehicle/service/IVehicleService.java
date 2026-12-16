package com.bory.gad.vehicle.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.vehicle.domain.Vehicle;

/**
 * 车辆档案服务。
 *
 * <p>本服务**不接收** vehicleStatus 的直接写入（除 LOCKED / SCRAPPED 两个管理动作），
 * 可用性一律由查询侧现算，见 {@link #pageInCompany}。
 */
public interface IVehicleService {

    Page<Vehicle> pageInCompany(Long companyId, long pageNum, long pageSize,
                                   String keyword, Long categoryId, String vehicleStatus);

    Vehicle getInCompany(Long companyId, Long id);

    Long saveInCompany(Vehicle entity);

    boolean updateInCompany(Vehicle entity);

    /** 逻辑删除。未报废车辆不允许删除。 */
    boolean removeInCompany(Long companyId, Long id);

    /** 报废：NORMAL/LOCKED → SCRAPPED，写状态历史。 */
    boolean scrap(Long companyId, Long id, String reason);

    /** 锁定/解锁：NORMAL ↔ LOCKED，写状态历史。 */
    boolean lock(Long companyId, Long id, boolean lock, String reason);
}
