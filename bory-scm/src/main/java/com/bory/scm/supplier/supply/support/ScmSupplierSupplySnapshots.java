package com.bory.scm.supplier.supply.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * G08 供货资格版本快照序列化与解析工具（含接收地点与发货地点范围）。
 */
public final class ScmSupplierSupplySnapshots
{
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ScmSupplierSupplySnapshots()
    {
    }

    public record ShippingSiteSnapshot(Long supplierSiteId, Integer isPrimary)
    {
    }

    public record SupplySnapshot(
            String qualificationCode,
            Long supplierId,
            Long supplierMaterialId,
            Long materialId,
            Long sourceId,
            Long sourceRelId,
            Integer sourceRelVersionNo,
            Long sourceSiteId,
            String receiveScopeType,
            List<Long> receiveLocationIds,
            List<ShippingSiteSnapshot> shippingSites,
            String expireAt)
    {
    }

    public static Snapshot build(SupplySnapshot snapshot)
    {
        if (snapshot == null)
        {
            throw new ServiceException("供货资格版本快照不能为空");
        }
        List<Long> locationIds = "ALL".equals(snapshot.receiveScopeType())
                ? List.of()
                : snapshot.receiveLocationIds() == null ? List.of()
                        : snapshot.receiveLocationIds().stream().filter(Objects::nonNull)
                                .distinct().sorted().toList();
        List<ShippingSiteSnapshot> shippingSites = snapshot.shippingSites() == null ? List.of()
                : snapshot.shippingSites().stream().filter(Objects::nonNull)
                        .map(site -> new ShippingSiteSnapshot(site.supplierSiteId(),
                                site.isPrimary() == null ? 0 : site.isPrimary()))
                        .sorted((a, b) -> Long.compare(a.supplierSiteId() == null ? 0L : a.supplierSiteId(),
                                b.supplierSiteId() == null ? 0L : b.supplierSiteId()))
                        .toList();
        SupplySnapshot normalized = new SupplySnapshot(snapshot.qualificationCode(), snapshot.supplierId(),
                snapshot.supplierMaterialId(), snapshot.materialId(), snapshot.sourceId(),
                snapshot.sourceRelId(), snapshot.sourceRelVersionNo(), snapshot.sourceSiteId(),
                snapshot.receiveScopeType(), locationIds, shippingSites, snapshot.expireAt());
        return ScmSnapshotSupport.build(normalized);
    }

    public static SupplySnapshot parse(String json)
    {
        if (json == null || json.isBlank())
        {
            throw new ServiceException("供货资格版本快照不能为空");
        }
        try
        {
            return MAPPER.readValue(json, SupplySnapshot.class);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("供货资格版本快照格式不合法：" + e.getOriginalMessage());
        }
    }

    public static List<Long> parseReceiveLocationIds(String json)
    {
        SupplySnapshot snapshot = parse(json);
        return snapshot.receiveLocationIds() == null ? List.of() : snapshot.receiveLocationIds();
    }

    public static List<ShippingSiteSnapshot> parseShippingSites(String json)
    {
        SupplySnapshot snapshot = parse(json);
        return snapshot.shippingSites() == null ? List.of() : snapshot.shippingSites();
    }

    public static LocalDateTime parseExpireAt(String json)
    {
        String expireAt = parse(json).expireAt();
        if (expireAt == null || expireAt.isBlank())
        {
            return null;
        }
        try
        {
            return LocalDateTime.parse(expireAt, FORMATTER);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException("供货资格版本失效时间格式不合法：" + expireAt);
        }
    }

    public static String format(LocalDateTime time)
    {
        return time == null ? null : FORMATTER.format(time);
    }
}
