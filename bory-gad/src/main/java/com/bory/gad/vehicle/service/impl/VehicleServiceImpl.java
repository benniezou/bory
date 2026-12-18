package com.bory.gad.vehicle.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.domain.VehicleCategory;
import com.bory.gad.vehicle.domain.VehicleStatusHistory;
import com.bory.gad.vehicle.mapper.VehicleCategoryMapper;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.mapper.VehicleStatusHistoryMapper;
import com.bory.gad.vehicle.service.IVehicleService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆档案实现。
 *
 * <p>三条硬规则，都来自 DDL 与既定决议：
 * <ol>
 *   <li><b>车牌可空</b>：厂内车 / 叉车没有车牌，唯一性校验遇 NULL 直接跳过。</li>
 *   <li><b>VIN 唯一性带 companyId</b>：跨公司调拨是「在目标公司新建记录」，
 *       同一 VIN 分属两家公司是合法状态，不能拦。</li>
 *   <li><b>里程 / 工时缓存不接受 API 直接写入</b>：只能由计量流水回写，
 *       否则任何人改一下表单就能把车辆的累计里程改小。</li>
 * </ol>
 */
@Service
public class VehicleServiceImpl implements IVehicleService {

    private static final Logger log = LoggerFactory.getLogger(VehicleServiceImpl.class);

    private final VehicleMapper vehicleMapper;

    private final VehicleCategoryMapper categoryMapper;

    private final VehicleStatusHistoryMapper statusHistoryMapper;

    public VehicleServiceImpl(VehicleMapper vehicleMapper,
                                 VehicleCategoryMapper categoryMapper,
                                 VehicleStatusHistoryMapper statusHistoryMapper) {
        this.vehicleMapper = vehicleMapper;
        this.categoryMapper = categoryMapper;
        this.statusHistoryMapper = statusHistoryMapper;
    }

    @Override
    public Page<Vehicle> pageInCompany(Long companyId, long pageNum, long pageSize,
                                          String keyword, Long categoryId, String vehicleStatus) {
        assertCompany(companyId);
        return vehicleMapper.selectPage(new Page<>(pageNum, pageSize), Wrappers.<Vehicle>lambdaQuery()
                .eq(Vehicle::getCompanyId, companyId)
                .eq(categoryId != null, Vehicle::getCategoryId, categoryId)
                .eq(vehicleStatus != null && !vehicleStatus.isEmpty(),
                        Vehicle::getVehicleStatus, vehicleStatus)
                .and(keyword != null && !keyword.isEmpty(), w -> w
                        .like(Vehicle::getVehicleCode, keyword)
                        .or().like(Vehicle::getVehicleName, keyword)
                        .or().like(Vehicle::getPlateNo, keyword)
                        .or().like(Vehicle::getVin, keyword))
                .orderByAsc(Vehicle::getVehicleCode));
    }

    @Override
    public Vehicle getInCompany(Long companyId, Long id) {
        assertCompany(companyId);
        Vehicle entity = vehicleMapper.selectById(id);
        if (entity == null || !companyId.equals(entity.getCompanyId())) {
            throw new ServiceException("车辆不存在或不属于当前公司");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveInCompany(Vehicle entity) {
        assertCompany(entity.getCompanyId());
        trim(entity);
        if (entity.getVehicleCode() == null || entity.getVehicleCode().isEmpty()) {
            throw new ServiceException("车辆编码不能为空");
        }
        if (entity.getVehicleName() == null || entity.getVehicleName().isEmpty()) {
            throw new ServiceException("车辆名称不能为空");
        }
        VehicleCategory category = assertCategoryUsable(entity.getCompanyId(), entity.getCategoryId());
        validateFuelType(entity.getFuelType());
        assertUnique(entity.getCompanyId(), entity.getVehicleCode(), entity.getPlateNo(),
                entity.getVin(), null);

        // 无牌车是合法状态，但「按里程计量的车」必须至少有一个识别号可用，
        // 否则保养到期时无法定位到具体车辆
        if (category.getRequireDriver() != null && category.getRequireDriver() == 1
                && (entity.getPlateNo() == null || entity.getPlateNo().isEmpty())
                && (entity.getVin() == null || entity.getVin().isEmpty())) {
            throw new ServiceException("该分类需要配驾驶员，车辆必须至少有车牌或 VIN 之一");
        }

        if (entity.getVehicleStatus() == null) {
            entity.setVehicleStatus(VehicleConstants.STATUS_NORMAL);
        } else if (!VehicleConstants.STATUS_NORMAL.equals(entity.getVehicleStatus())) {
            // 建档只能是 NORMAL；LOCKED / SCRAPPED 必须走 lock / scrap 接口，才留得下历史
            throw new ServiceException("新建车辆时状态只能为 NORMAL，锁定与报废请走对应操作");
        }
        // 里程 / 工时一律从 0 起，由计量流水回写
        entity.setCurrentMileageKm(BigDecimal.ZERO);
        entity.setCurrentWorkHours(BigDecimal.ZERO);
        entity.setLastMeterRecordId(null);
        if (entity.getSeatCount() == null) {
            entity.setSeatCount(5);
        }
        entity.setVersionNo(0);
        entity.setDelFlag("0");
        Long userId = currentUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        vehicleMapper.insert(entity);

        writeHistory(entity, null, VehicleConstants.STATUS_NORMAL, "建档", "VEHICLE", entity.getId());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateInCompany(Vehicle entity) {
        assertCompany(entity.getCompanyId());
        if (entity.getId() == null) {
            throw new ServiceException("车辆ID不能为空");
        }
        Vehicle old = getInCompany(entity.getCompanyId(), entity.getId());
        trim(entity);
        assertCategoryUsable(entity.getCompanyId(), entity.getCategoryId());
        validateFuelType(entity.getFuelType());
        assertUnique(entity.getCompanyId(), entity.getVehicleCode(), entity.getPlateNo(),
                entity.getVin(), entity.getId());

        // 以下四类字段不接受表单写入，防止绕过计量流水与状态机
        entity.setVehicleStatus(old.getVehicleStatus());
        entity.setCurrentMileageKm(old.getCurrentMileageKm());
        entity.setCurrentWorkHours(old.getCurrentWorkHours());
        entity.setLastMeterRecordId(old.getLastMeterRecordId());
        entity.setUpdateBy(currentUserId());

        int rows = vehicleMapper.update(entity, Wrappers.<Vehicle>lambdaUpdate()
                .eq(Vehicle::getId, entity.getId())
                .eq(Vehicle::getCompanyId, entity.getCompanyId())
                .eq(Vehicle::getVersionNo, old.getVersionNo())
                .setSql("version_no = version_no + 1"));
        if (rows != 1) {
            throw new ServiceException("车辆已被他人修改，请刷新后重试");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeInCompany(Long companyId, Long id) {
        Vehicle old = getInCompany(companyId, id);
        if (!VehicleConstants.STATUS_SCRAPPED.equals(old.getVehicleStatus())) {
            throw new ServiceException("只有已报废车辆可以删除；在用车辆请先走报废流程");
        }
        return vehicleMapper.deleteById(id) == 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean scrap(Long companyId, Long id, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new ServiceException("报废原因不能为空");
        }
        Vehicle old = getInCompany(companyId, id);
        if (VehicleConstants.STATUS_SCRAPPED.equals(old.getVehicleStatus())) {
            return true;
        }
        changeStatus(companyId, old, VehicleConstants.STATUS_SCRAPPED, reason.trim());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean lock(Long companyId, Long id, boolean lock, String reason) {
        Vehicle old = getInCompany(companyId, id);
        String target = lock ? VehicleConstants.STATUS_LOCKED : VehicleConstants.STATUS_NORMAL;
        if (target.equals(old.getVehicleStatus())) {
            return true;
        }
        if (VehicleConstants.STATUS_SCRAPPED.equals(old.getVehicleStatus())) {
            throw new ServiceException("已报废车辆不能锁定或解锁");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new ServiceException("锁定/解锁原因不能为空");
        }
        changeStatus(companyId, old, target, reason.trim());
        return true;
    }

    // ------------------------------------------------------------ 内部

    private void changeStatus(Long companyId, Vehicle old, String target, String reason) {
        String from = old.getVehicleStatus();
        // 条件更新做 CAS：只有当前状态仍是读到的那个值才改，避免两人同时点报废各写一条历史
        int rows = vehicleMapper.update(null, Wrappers.<Vehicle>lambdaUpdate()
                .eq(Vehicle::getId, old.getId())
                .eq(Vehicle::getCompanyId, companyId)
                .eq(Vehicle::getVehicleStatus, from)
                .set(Vehicle::getVehicleStatus, target)
                .set(Vehicle::getUpdateBy, currentUserId())
                .setSql("version_no = version_no + 1"));
        if (rows != 1) {
            throw new ServiceException("车辆状态刚被他人修改，请刷新后重试");
        }
        writeHistory(old, from, target, reason, "MANUAL", old.getId());
    }

    private void writeHistory(Vehicle vehicle, String from, String to,
                              String reason, String docType, Long docId) {
        VehicleStatusHistory h = new VehicleStatusHistory();
        h.setCompanyId(vehicle.getCompanyId());
        h.setVehicleId(vehicle.getId());
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangeReason(reason);
        h.setSourceDocType(docType);
        h.setSourceDocId(docId);
        h.setMileageAtChange(vehicle.getCurrentMileageKm());
        Long userId = currentUserId();
        h.setOperatorId(userId);
        h.setCreateBy(userId);
        h.setChangedAt(LocalDateTime.now());
        h.setIdempotencyKey(String.join("|",
                String.valueOf(vehicle.getId()),
                from == null ? "" : from,
                to,
                docType,
                String.valueOf(docId),
                String.valueOf(System.currentTimeMillis())));
        statusHistoryMapper.insert(h);
    }

    private VehicleCategory assertCategoryUsable(Long companyId, Long categoryId) {
        if (categoryId == null) {
            throw new ServiceException("车辆分类不能为空");
        }
        VehicleCategory category = categoryMapper.selectById(categoryId);
        if (category == null || !companyId.equals(category.getCompanyId())) {
            throw new ServiceException("车辆分类不存在或不属于当前公司");
        }
        if (!VehicleConstants.CATEGORY_ACTIVE.equals(category.getStatus())) {
            throw new ServiceException("车辆分类已停用，不能挂车辆");
        }
        return category;
    }

    private void validateFuelType(String fuelType) {
        if (fuelType != null && !VehicleConstants.FUEL_TYPES.contains(fuelType)) {
            throw new ServiceException("能源类型取值非法：" + fuelType);
        }
    }

    /**
     * 三个唯一键的预检。车牌与 VIN 允许为空 —— 空的跳过，交给数据库的 NULL 语义处理。
     * 这里查一次只是为了让报错可读；真正的兜底仍然是唯一索引。
     */
    private void assertUnique(Long companyId, String vehicleCode, String plateNo,
                              String vin, Long excludeId) {
        Long codeCount = vehicleMapper.selectCount(Wrappers.<Vehicle>lambdaQuery()
                .eq(Vehicle::getCompanyId, companyId)
                .eq(Vehicle::getVehicleCode, vehicleCode)
                .ne(excludeId != null, Vehicle::getId, excludeId));
        if (codeCount != null && codeCount > 0) {
            throw new ServiceException("车辆编码已存在：" + vehicleCode);
        }
        if (plateNo != null && !plateNo.isEmpty()) {
            Long plateCount = vehicleMapper.selectCount(Wrappers.<Vehicle>lambdaQuery()
                    .eq(Vehicle::getCompanyId, companyId)
                    .eq(Vehicle::getPlateNo, plateNo)
                    .ne(excludeId != null, Vehicle::getId, excludeId));
            if (plateCount != null && plateCount > 0) {
                throw new ServiceException("车牌号已存在：" + plateNo);
            }
        }
        if (vin != null && !vin.isEmpty()) {
            Long vinCount = vehicleMapper.selectCount(Wrappers.<Vehicle>lambdaQuery()
                    .eq(Vehicle::getCompanyId, companyId)
                    .eq(Vehicle::getVin, vin)
                    .ne(excludeId != null, Vehicle::getId, excludeId));
            if (vinCount != null && vinCount > 0) {
                throw new ServiceException("VIN 已存在：" + vin);
            }
        }
    }

    private void trim(Vehicle e) {
        if (e.getVehicleCode() != null) {
            e.setVehicleCode(e.getVehicleCode().trim().toUpperCase());
        }
        if (e.getPlateNo() != null) {
            String p = e.getPlateNo().trim().toUpperCase();
            // 空串不是「无车牌」，NULL 才是。空串会占用唯一键，把第二台无牌车挡在门外
            e.setPlateNo(p.isEmpty() ? null : p);
        }
        if (e.getVin() != null) {
            String v = e.getVin().trim().toUpperCase();
            e.setVin(v.isEmpty() ? null : v);
        }
    }

    private void assertCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("公司ID不能为空");
        }
    }

    private Long currentUserId() {
        try {
            return SecurityUtils.getUserId();
        } catch (Exception ex) {
            log.warn("VehicleServiceImpl 获取当前登录用户ID失败，按未登录处理", ex);
            return null;
        }
    }
}
