package com.bory.sop.service;

import java.util.List;

import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopNewVersionRequest;
import com.bory.sop.domain.dto.SopResumeRequest;
import com.bory.sop.domain.dto.SopRetireRequest;
import com.bory.sop.domain.dto.SopSuspendRequest;
import com.bory.sop.domain.dto.SopVersionUpdateRequest;
import com.bory.sop.domain.vo.SopVersionDetailVO;

/**
 * SOP 版本服务（§3.1.3/§4）：七态状态机命令入口。
 * <p>I3 纪律：不存在通用状态 UPDATE 接口；所有状态迁移经本服务守卫。</p>
 */
public interface ISopVersionService
{
    List<SopVersion> listBySop(Long sopId);

    SopVersion get(Long versionId);

    SopVersionDetailVO detail(Long versionId);

    /** 新建修订版本（DRAFT）；rollbackFromVersionId 非空=回退型（复制内容、留溯源）。 */
    Long createDraft(Long sopId, SopNewVersionRequest request, Long operatorId);

    /** 仅 DRAFT 可改：步骤全量替换（终态列保护，PM-68C D09）。 */
    void saveSteps(Long versionId, List<SopStep> steps, Long operatorId);

    /** 仅 DRAFT 可改：资料全量替换；文件本体走 DMS file_id。 */
    void saveMedias(Long versionId, List<SopMedia> medias, Long operatorId);

    /** 仅 DRAFT 可改：版本属性（生效/失效时间、变更说明），非空字段覆盖。 */
    void updateVersionAttrs(Long versionId, SopVersionUpdateRequest request, Long operatorId);

    /** SUBMIT：DRAFT→REVIEWING；canonical 快照+策略快照冻结+effective_time 必填。 */
    void submit(Long versionId, Long operatorId);

    /** SUSPEND：任意活跃态→SUSPENDED；不动指针；原因必填。 */
    void suspend(Long versionId, SopSuspendRequest request, Long operatorId);

    /** RESUME：SUSPENDED→EFFECTIVE/SCHEDULED；G07 双情形。 */
    void resume(Long versionId, SopResumeRequest request, Long operatorId);

    /** RETIRE：→RETIRED 不可回；事件 SOP_VERSION_RETIRED → 规则侧 STALE（消费在 ESOP 线）。 */
    void retire(Long versionId, SopRetireRequest request, Long operatorId);

    /** 快照回放读取（sop:standard:version：只读原始快照，FE-07 视图 A）。 */
    SopContentSnapshot getSnapshot(Long versionId);

    /** 员工侧阅读：仅当前生效版本返回内容快照（非 EFFECTIVE 拒绝）。 */
    SopContentSnapshot getEffectiveSnapshot(Long versionId);

    List<SopStep> listSteps(Long versionId);

    List<SopMedia> listMedias(Long versionId);
}
