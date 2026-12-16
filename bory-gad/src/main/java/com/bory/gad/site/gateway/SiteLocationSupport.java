package com.bory.gad.site.gateway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;

/**
 * 地点主档（site）路径拼装辅助：按物化路径 node_path 汇总祖先名称。
 */
final class SiteLocationSupport {

    private SiteLocationSupport() {
    }

    static String fullPath(SiteMapper siteMapper, Site site) {
        if (site == null) {
            return null;
        }
        List<Long> ancestorIds = parseIds(site.getNodePath());
        if (ancestorIds.isEmpty()) {
            return site.getSiteName();
        }
        Map<Long, Site> siteById = new HashMap<Long, Site>();
        List<Site> sites = siteMapper.selectBatchIds(ancestorIds);
        if (sites != null) {
            for (Site item : sites) {
                siteById.put(item.getId(), item);
            }
        }
        List<String> names = new ArrayList<String>();
        for (Long id : ancestorIds) {
            Site item = siteById.get(id);
            if (item != null && item.getSiteName() != null && !item.getSiteName().isBlank()) {
                names.add(item.getSiteName());
            }
        }
        return names.isEmpty() ? site.getSiteName() : String.join(" / ", names);
    }

    private static List<Long> parseIds(String nodePath) {
        List<Long> ids = new ArrayList<Long>();
        if (nodePath == null || nodePath.isBlank()) {
            return ids;
        }
        for (String segment : nodePath.split("/")) {
            if (segment.isBlank() || "0".equals(segment)) {
                continue;
            }
            ids.add(Long.valueOf(segment));
        }
        return ids;
    }
}
