package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class CatalogRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("modelCode", rs.getString("model_code"));
        m.put("displayName", rs.getString("display_name"));
        m.put("brief", rs.getString("brief"));
        m.put("category", rs.getString("category"));
        m.put("series", rs.getString("series"));
        m.put("inputModalities", rs.getString("input_modalities"));
        m.put("outputModalities", rs.getString("output_modalities"));
        m.put("scenes", rs.getString("scenes"));
        m.put("supportParams", rs.getString("support_params"));
        m.put("routeBlurb", rs.getString("route_blurb"));
        m.put("providerId", rs.getLong("provider_id"));
        long contractId = rs.getLong("contract_id");
        m.put("contractId", rs.wasNull() ? null : contractId);
        long channelId = rs.getLong("channel_id");
        m.put("channelId", rs.wasNull() ? null : channelId);
        m.put("priceIn", rs.getLong("price_in"));
        m.put("priceOut", rs.getLong("price_out"));
        long officialIn = rs.getLong("official_price_in");
        m.put("officialPriceIn", rs.wasNull() ? null : officialIn);
        long officialOut = rs.getLong("official_price_out");
        m.put("officialPriceOut", rs.wasNull() ? null : officialOut);
        m.put("badgeText", rs.getString("badge_text"));
        int ctx = rs.getInt("ctx_length");
        m.put("ctxLength", rs.wasNull() ? null : ctx);
        m.put("paramNote", rs.getString("param_note"));
        m.put("logoUrl", rs.getString("logo_url"));
        m.put("markLetter", rs.getString("mark_letter"));
        m.put("hotPick", rs.getInt("hot_pick"));
        m.put("visibleC", rs.getInt("visible_c"));
        m.put("visibleB", rs.getInt("visible_b"));
        m.put("chatEnabled", rs.getInt("chat_enabled"));
        m.put("status", rs.getInt("status"));
        m.put("sortNo", rs.getInt("sort_no"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
        return m;
    };

    public CatalogRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> list(Long providerId, Integer status, Integer visibleC, Integer visibleB, Integer hotPick) {
        StringBuilder sql = new StringBuilder("SELECT * FROM zs_model_catalog WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (providerId != null) {
            sql.append(" AND provider_id=?");
            args.add(providerId);
        }
        if (status != null) {
            sql.append(" AND status=?");
            args.add(status);
        }
        if (visibleC != null) {
            sql.append(" AND visible_c=?");
            args.add(visibleC);
        }
        if (visibleB != null) {
            sql.append(" AND visible_b=?");
            args.add(visibleB);
        }
        if (hotPick != null) {
            sql.append(" AND hot_pick=?");
            args.add(hotPick);
        }
        sql.append(" ORDER BY sort_no ASC, id DESC");
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    /** C 端广场：已上架且对 C 可见；带厂商展示字段。 */
    public List<Map<String, Object>> listPlaza(Long providerId, Integer hotPick, String q) {
        StringBuilder sql = new StringBuilder(
                "SELECT c.*, p.name AS provider_name, p.short_name AS provider_short, p.logo_url AS provider_logo "
                        + "FROM zs_model_catalog c "
                        + "LEFT JOIN zs_provider p ON p.id = c.provider_id "
                        + "WHERE c.status=1 AND c.visible_c=1"
        );
        List<Object> args = new ArrayList<>();
        if (providerId != null) {
            sql.append(" AND c.provider_id=?");
            args.add(providerId);
        }
        if (hotPick != null) {
            sql.append(" AND c.hot_pick=?");
            args.add(hotPick);
        }
        if (q != null && !q.isBlank()) {
            sql.append(" AND (c.display_name LIKE ? OR c.model_code LIKE ? OR IFNULL(c.brief,'') LIKE ?)");
            String like = "%" + q.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY c.hot_pick DESC, c.sort_no ASC, c.id DESC");
        return jdbc.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = MAPPER.mapRow(rs, i);
            if (m == null) {
                return null;
            }
            m.put("providerName", rs.getString("provider_name"));
            m.put("providerShort", rs.getString("provider_short"));
            m.put("providerLogo", rs.getString("provider_logo"));
            return m;
        }, args.toArray());
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query("SELECT * FROM zs_model_catalog WHERE id=?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public Map<String, Object> findByModelCode(String modelCode) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT * FROM zs_model_catalog WHERE model_code=?", MAPPER, modelCode
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public boolean existsByModelCode(String modelCode, Long excludeId) {
        Integer n;
        if (excludeId == null) {
            n = jdbc.queryForObject("SELECT COUNT(1) FROM zs_model_catalog WHERE model_code=?", Integer.class, modelCode);
        } else {
            n = jdbc.queryForObject(
                    "SELECT COUNT(1) FROM zs_model_catalog WHERE model_code=? AND id<>?",
                    Integer.class, modelCode, excludeId
            );
        }
        return n != null && n > 0;
    }

    public long insert(String modelCode, String displayName, String brief, String category,
                       String series, String inputModalities, String outputModalities,
                       String scenes, String supportParams, String routeBlurb, long providerId,
                       Long contractId, Long channelId, long priceIn, long priceOut,
                       Long officialPriceIn, Long officialPriceOut, String badgeText,
                       Integer ctxLength, String paramNote, String logoUrl, String markLetter,
                       int hotPick, int visibleC, int visibleB, int chatEnabled, int status, int sortNo) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_model_catalog ("
                            + "model_code, display_name, brief, category, series, input_modalities, output_modalities, "
                            + "scenes, support_params, route_blurb, provider_id, contract_id, channel_id, "
                            + "price_in, price_out, official_price_in, official_price_out, badge_text, "
                            + "ctx_length, param_note, logo_url, mark_letter, hot_pick, "
                            + "visible_c, visible_b, chat_enabled, status, sort_no"
                            + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            bind(ps, modelCode, displayName, brief, category, series, inputModalities, outputModalities,
                    scenes, supportParams, routeBlurb, providerId, contractId, channelId,
                    priceIn, priceOut, officialPriceIn, officialPriceOut, badgeText,
                    ctxLength, paramNote, logoUrl, markLetter, hotPick,
                    visibleC, visibleB, chatEnabled, status, sortNo);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int update(long id, String modelCode, String displayName, String brief, String category,
                      String series, String inputModalities, String outputModalities,
                      String scenes, String supportParams, String routeBlurb, long providerId,
                      Long contractId, Long channelId, long priceIn, long priceOut,
                      Long officialPriceIn, Long officialPriceOut, String badgeText,
                      Integer ctxLength, String paramNote, String logoUrl, String markLetter,
                      int hotPick, int visibleC, int visibleB, int chatEnabled, int status, int sortNo) {
        return jdbc.update(
                "UPDATE zs_model_catalog SET "
                        + "model_code=?, display_name=?, brief=?, category=?, series=?, "
                        + "input_modalities=?, output_modalities=?, scenes=?, support_params=?, route_blurb=?, "
                        + "provider_id=?, contract_id=?, channel_id=?, "
                        + "price_in=?, price_out=?, official_price_in=?, official_price_out=?, badge_text=?, "
                        + "ctx_length=?, param_note=?, logo_url=?, mark_letter=?, hot_pick=?, "
                        + "visible_c=?, visible_b=?, chat_enabled=?, status=?, sort_no=? WHERE id=?",
                modelCode, displayName, brief, category, series, inputModalities, outputModalities,
                scenes, supportParams, routeBlurb, providerId, contractId, channelId,
                priceIn, priceOut, officialPriceIn, officialPriceOut, badgeText,
                ctxLength, paramNote, logoUrl, markLetter, hotPick,
                visibleC, visibleB, chatEnabled, status, sortNo, id
        );
    }

    public int updateStatus(long id, int status) {
        return jdbc.update("UPDATE zs_model_catalog SET status=? WHERE id=?", status, id);
    }

    private static void bind(PreparedStatement ps, String modelCode, String displayName, String brief,
                             String category, String series, String inputModalities, String outputModalities,
                             String scenes, String supportParams, String routeBlurb, long providerId,
                             Long contractId, Long channelId, long priceIn, long priceOut,
                             Long officialPriceIn, Long officialPriceOut, String badgeText,
                             Integer ctxLength, String paramNote, String logoUrl, String markLetter,
                             int hotPick, int visibleC, int visibleB, int chatEnabled, int status, int sortNo)
            throws java.sql.SQLException {
        ps.setString(1, modelCode);
        ps.setString(2, displayName);
        ps.setString(3, brief);
        ps.setString(4, category);
        ps.setString(5, series);
        ps.setString(6, inputModalities);
        ps.setString(7, outputModalities);
        ps.setString(8, scenes);
        ps.setString(9, supportParams);
        ps.setString(10, routeBlurb);
        ps.setLong(11, providerId);
        if (contractId == null) {
            ps.setObject(12, null);
        } else {
            ps.setLong(12, contractId);
        }
        if (channelId == null) {
            ps.setObject(13, null);
        } else {
            ps.setLong(13, channelId);
        }
        ps.setLong(14, priceIn);
        ps.setLong(15, priceOut);
        if (officialPriceIn == null) {
            ps.setObject(16, null);
        } else {
            ps.setLong(16, officialPriceIn);
        }
        if (officialPriceOut == null) {
            ps.setObject(17, null);
        } else {
            ps.setLong(17, officialPriceOut);
        }
        ps.setString(18, badgeText);
        if (ctxLength == null) {
            ps.setObject(19, null);
        } else {
            ps.setInt(19, ctxLength);
        }
        ps.setString(20, paramNote);
        ps.setString(21, logoUrl);
        ps.setString(22, markLetter);
        ps.setInt(23, hotPick);
        ps.setInt(24, visibleC);
        ps.setInt(25, visibleB);
        ps.setInt(26, chatEnabled);
        ps.setInt(27, status);
        ps.setInt(28, sortNo);
    }
}
