package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 广场详情多供应商/线路展示。调用转发仍走目录默认 channel_id。
 */
@Repository
public class ModelRouteRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("catalogId", rs.getLong("catalog_id"));
        long channelId = rs.getLong("channel_id");
        m.put("channelId", rs.wasNull() ? null : channelId);
        m.put("displayName", rs.getString("display_name"));
        int latency = rs.getInt("latency_ms");
        m.put("latencyMs", rs.wasNull() ? null : latency);
        m.put("throughput", rs.getString("throughput"));
        int stability = rs.getInt("stability");
        m.put("stability", rs.wasNull() ? null : stability);
        int ctx = rs.getInt("ctx_length");
        m.put("ctxLength", rs.wasNull() ? null : ctx);
        int maxOut = rs.getInt("max_out");
        m.put("maxOut", rs.wasNull() ? null : maxOut);
        m.put("priceIn", rs.getLong("price_in"));
        m.put("priceOut", rs.getLong("price_out"));
        long cache = rs.getLong("price_cache");
        m.put("priceCache", rs.wasNull() ? null : cache);
        m.put("sortNo", rs.getInt("sort_no"));
        m.put("status", rs.getInt("status"));
        return m;
    };

    public ModelRouteRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> listActiveByCatalogId(long catalogId) {
        return jdbc.query(
                "SELECT * FROM zs_model_route WHERE catalog_id=? AND status=1 ORDER BY sort_no DESC, id ASC",
                MAPPER,
                catalogId
        );
    }

    public List<Map<String, Object>> listByCatalogId(long catalogId) {
        return jdbc.query(
                "SELECT * FROM zs_model_route WHERE catalog_id=? ORDER BY sort_no DESC, id ASC",
                MAPPER,
                catalogId
        );
    }

    public int deleteByCatalogId(long catalogId) {
        return jdbc.update("DELETE FROM zs_model_route WHERE catalog_id=?", catalogId);
    }

    public List<Long> listCatalogIdsByChannelId(long channelId) {
        return jdbc.query(
                "SELECT DISTINCT catalog_id FROM zs_model_route WHERE channel_id=? ORDER BY catalog_id",
                (rs, i) -> rs.getLong("catalog_id"),
                channelId
        );
    }

    public void insertSimple(long catalogId, Long channelId, String displayName,
                             long priceIn, long priceOut, Integer ctxLength, int sortNo) {
        jdbc.update(
                "INSERT INTO zs_model_route (catalog_id, channel_id, display_name, ctx_length, price_in, price_out, sort_no, status) "
                        + "VALUES (?,?,?,?,?,?,?,1)",
                catalogId, channelId, displayName, ctxLength, priceIn, priceOut, sortNo
        );
    }
}
