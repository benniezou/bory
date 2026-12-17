package com.bory.gad.resource.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.archive.dto.ResourceArchiveQuery;
import com.bory.gad.resource.archive.dto.ResourceArchiveUpsertRequest;
import com.bory.gad.resource.archive.dto.ResourceLocationChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceOwnershipChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceStatusChangeRequest;
import com.bory.gad.resource.archive.vo.ResourceArchiveDetailVO;
import com.bory.gad.resource.archive.vo.ResourceArchiveVO;
import com.bory.gad.resource.archive.vo.ResourceLocationHistoryVO;
import com.bory.gad.resource.archive.vo.ResourceOwnershipVO;
import com.bory.gad.resource.archive.vo.ResourceSourceVO;
import com.bory.gad.resource.archive.vo.ResourceStatusHistoryVO;
import com.bory.gad.resource.archive.vo.ResourceVersionVO;

import java.util.List;

/** 办公资源档案服务（gad_resource 及动态属性/版本/状态/来源/地点/归属历史）。 */
public interface IResourceArchiveService {

    IPage<ResourceArchiveVO> page(ResourceArchiveQuery query);

    ResourceArchiveDetailVO detail(Long companyId, Long id);

    String create(ResourceArchiveUpsertRequest request, String rawKey);

    void update(ResourceArchiveUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void changeStatus(Long companyId, Long id, ResourceStatusChangeRequest request, String rawKey);

    List<ResourceVersionVO> versions(Long companyId, Long id);

    List<ResourceStatusHistoryVO> statusHistory(Long companyId, Long id);

    List<ResourceSourceVO> sources(Long companyId, Long id);

    List<ResourceLocationHistoryVO> locationHistory(Long companyId, Long id);

    void changeLocation(Long companyId, Long id, ResourceLocationChangeRequest request, String rawKey);

    List<ResourceOwnershipVO> ownership(Long companyId, Long id);

    void changeOwnership(Long companyId, Long id, ResourceOwnershipChangeRequest request, String rawKey);
}
