package com.bory.eam.inspection.support;

import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.dto.InspUploadFileRow;
import com.bory.eam.inspection.dto.InspUserRow;
import com.bory.eam.inspection.mapper.InspReferenceMapper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.inspection.constants.InspConstants;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外部对象端口：把地点/设备/文件依赖收敛为只读适配，不向其他模块写入。
 * 主档不可用时给出明确业务拒绝，任务内保存快照用于长期追溯。
 */
@Component
public class InspObjectPort {

    private final InspReferenceMapper referenceMapper;
    private final InspSupport support;

    public InspObjectPort(InspReferenceMapper referenceMapper, InspSupport support) {
        this.referenceMapper = referenceMapper;
        this.support = support;
    }

    public InspObjectRow requireObject(String objectType, Long objectId) {
        String type = support.requireEnum(objectType, InspConstants.OBJECT_TYPES, "对象类型");
        if (objectId == null || objectId <= 0) {
            throw new ServiceException("对象ID不能为空");
        }
        if (InspConstants.OBJECT_LOCATION.equals(type)) {
            return requireLocation(referenceMapper.selectSiteDetail(objectId), objectId);
        }
        return requireEquipment(referenceMapper.selectEquipment(objectId), objectId);
    }

    public InspObjectRow requireObjectByCode(String objectType, String code) {
        String type = support.requireEnum(objectType, InspConstants.OBJECT_TYPES, "对象类型");
        String normalizedCode = support.requireText(code, "二维码编码", 128);
        if (InspConstants.OBJECT_LOCATION.equals(type)) {
            return requireLocation(singleRow(referenceMapper.selectSitesByCode(normalizedCode), type, normalizedCode),
                    normalizedCode);
        }
        return requireEquipment(singleRow(referenceMapper.selectEquipmentsByCode(normalizedCode), type, normalizedCode),
                normalizedCode);
    }

    private InspObjectRow singleRow(List<InspObjectRow> rows, String type, String code) {
        String label = InspConstants.OBJECT_LOCATION.equals(type) ? "地点" : "设备";
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException(label + "不存在或已删除：" + code);
        }
        if (rows.size() > 1) {
            throw new ServiceException(label + "编码匹配到多条记录，请使用唯一编码：" + code);
        }
        return rows.get(0);
    }

    private InspObjectRow requireLocation(InspObjectRow site, Object identifier) {
        if (site == null) {
            throw new ServiceException("地点不存在或已删除：" + identifier);
        }
        if (!"ENABLED".equalsIgnoreCase(site.getStatus())) {
            throw new ServiceException("地点未启用，不能用于巡检：" + identifier);
        }
        site.setSnapshotJson(snapshotJson(site));
        return site;
    }

    private InspObjectRow requireEquipment(InspObjectRow equipment, Object identifier) {
        if (equipment == null) {
            throw new ServiceException("设备不存在或已删除：" + identifier);
        }
        if ("SCRAPPED".equalsIgnoreCase(equipment.getStatus())) {
            throw new ServiceException("设备已报废，不能用于点检：" + identifier);
        }
        if (support.text(equipment.getLocationName(), "地点名称", 128) == null) {
            equipment.setLocationName(null);
        }
        equipment.setSnapshotJson(snapshotJson(equipment));
        return equipment;
    }

    public Map<String, Object> snapshot(String objectType, Long objectId) {
        InspObjectRow row = requireObject(objectType, objectId);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("objectType", objectType);
        map.put("objectId", String.valueOf(row.getId()));
        map.put("objectCode", row.getCode());
        map.put("objectName", row.getName());
        map.put("status", row.getStatus());
        map.put("locationName", row.getLocationName());
        map.put("snapshotAt", java.time.LocalDateTime.now().toString());
        return map;
    }

    /** 查询执行人（可空）；用于计划对象校验与任务快照。 */
    public InspUserRow findUser(Long userId) {
        if (userId == null || userId <= 0) {
            return null;
        }
        return referenceMapper.selectUser(userId);
    }

    /** 校验执行人存在且未删除。 */
    public InspUserRow requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new ServiceException("执行人不能为空");
        }
        InspUserRow user = referenceMapper.selectUser(userId);
        if (user == null) {
            throw new ServiceException("执行人不存在或已删除：" + userId);
        }
        return user;
    }

    public Long requireUploadFile(Long fileId) {
        if (fileId == null || fileId <= 0) {
            throw new ServiceException("文件ID不能为空");
        }
        InspUploadFileRow row = referenceMapper.selectUploadFile(fileId);
        if (row == null) {
            throw new ServiceException("文件不存在或未上传完成：" + fileId);
        }
        return row.getFileId();
    }

    public String resolveFileName(Long fileId, String providedName) {
        if (support.text(providedName, "文件名", 255) != null) {
            return providedName.trim();
        }
        InspUploadFileRow row = referenceMapper.selectUploadFile(requireUploadFile(fileId));
        return row != null && row.getOriginalName() != null ? row.getOriginalName() : ("file-" + fileId);
    }

    private String snapshotJson(InspObjectRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", String.valueOf(row.getId()));
        map.put("code", row.getCode());
        map.put("name", row.getName());
        map.put("status", row.getStatus());
        map.put("locationName", row.getLocationName());
        return support.toJson(map);
    }
}
