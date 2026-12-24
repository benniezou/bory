package com.bory.scm.supplier.qualification.support;

import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * G07 供应商资质版本快照序列化与解析工具（含资质适用范围）。
 */
public final class ScmSupplierQualificationSnapshots
{
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private ScmSupplierQualificationSnapshots()
    {
    }

    public record QualificationSnapshot(
            String qualificationCode,
            String ownerType,
            Long ownerId,
            Long qualificationTypeId,
            String qualificationName,
            String certificateNo,
            String issuingAuthority,
            String issueDate,
            String effectiveDate,
            String expireDate,
            Long fileId,
            List<ScopeSnapshot> scopes)
    {
    }

    public record ScopeSnapshot(
            String scopeType,
            Long materialCategoryId,
            Long materialId,
            String businessScopeCode,
            Long sourceSiteId)
    {
    }

    public static Snapshot build(QualificationSnapshot snapshot)
    {
        if (snapshot == null)
        {
            throw new ServiceException("资质版本快照不能为空");
        }
        List<ScopeSnapshot> scopes = snapshot.scopes() == null ? List.of() : snapshot.scopes();
        QualificationSnapshot normalized = new QualificationSnapshot(snapshot.qualificationCode(),
                snapshot.ownerType(), snapshot.ownerId(), snapshot.qualificationTypeId(),
                snapshot.qualificationName(), snapshot.certificateNo(), snapshot.issuingAuthority(),
                snapshot.issueDate(), snapshot.effectiveDate(), snapshot.expireDate(),
                snapshot.fileId(), scopes);
        return ScmSnapshotSupport.build(normalized);
    }

    public static QualificationSnapshot parse(String json)
    {
        if (json == null || json.isBlank())
        {
            throw new ServiceException("资质版本快照不能为空");
        }
        try
        {
            return MAPPER.readValue(json, QualificationSnapshot.class);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("资质版本快照格式不合法：" + e.getOriginalMessage());
        }
    }

    public static List<ScopeSnapshot> parseScopes(String json)
    {
        QualificationSnapshot snapshot = parse(json);
        return snapshot.scopes() == null ? List.of() : snapshot.scopes();
    }
}
