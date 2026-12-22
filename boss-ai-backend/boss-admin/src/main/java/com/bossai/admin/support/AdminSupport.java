package com.bossai.admin.support;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.common.web.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.mybatis.spring.SqlSessionTemplate;
import org.postgresql.util.PGobject;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** boss-admin 通用助手：MyBatis XML 语句执行、snake_case 转 camelCase、分页与参数解析 */
@Component
@RequiredArgsConstructor
public class AdminSupport {

    private static final ObjectMapper OM = new ObjectMapper();
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final java.util.Set<String> JSON_COLUMNS = new java.util.HashSet<>(java.util.Arrays.asList(
            "extra", "images", "evidence", "package_snapshot", "grant_config", "benefits", "photo_urls",
            "snapshot", "content", "tags", "blocked_company_ids", "audience", "channels", "result"));

    private final SqlSessionTemplate sqlSession;
    private final CryptoService cryptoService;

    // ------------------------------------------------------------------ MyBatis XML 语句执行（SQL 统一维护在 resources/mapper/admin/*.xml）

    private static Map<String, Object> positional(Object... args) {
        Map<String, Object> params = new LinkedHashMap<>();
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                params.put("p" + i, args[i]);
            }
        }
        return params;
    }

    private static List<Map<String, Object>> convertRows(List<Map<String, Object>> raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw != null) {
            for (Map<String, Object> row : raw) {
                out.add(convertMap(row));
            }
        }
        return out;
    }

    private static Map<String, Object> convertMap(Map<String, Object> raw) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (raw != null) {
            for (Map.Entry<String, Object> e : raw.entrySet()) {
                String key = e.getKey();
                Object val = convert(e.getValue());
                if (val instanceof String && JSON_COLUMNS.contains(key.toLowerCase())) {
                    String s = ((String) val).trim();
                    if (s.startsWith("{") || s.startsWith("[")) {
                        try {
                            val = OM.readValue(s, Object.class);
                        } catch (Exception ignored) {
                            // 非合法 JSON 文本保持原样
                        }
                    }
                }
                m.put(camel(key), val);
            }
        }
        return m;
    }

    public List<Map<String, Object>> xmlList(String statement, Object... args) {
        return convertRows(sqlSession.selectList(statement, positional(args)));
    }

    public List<Map<String, Object>> xmlList(String statement, Map<String, Object> params) {
        return convertRows(sqlSession.selectList(statement, params));
    }

    public Map<String, Object> xmlOne(String statement, Object... args) {
        List<Map<String, Object>> list = xmlList(statement, args);
        return list.isEmpty() ? null : list.get(0);
    }

    public Map<String, Object> xmlOne(String statement, Map<String, Object> params) {
        List<Map<String, Object>> list = xmlList(statement, params);
        return list.isEmpty() ? null : list.get(0);
    }

    public long xmlCount(String statement, Object... args) {
        Object v = sqlSession.selectOne(statement, positional(args));
        return v instanceof Number ? ((Number) v).longValue() : 0L;
    }

    public long xmlCount(String statement, Map<String, Object> params) {
        Object v = sqlSession.selectOne(statement, params);
        return v instanceof Number ? ((Number) v).longValue() : 0L;
    }

    public int xmlUpdate(String statement, Object... args) {
        return sqlSession.update(statement, positional(args));
    }

    public int xmlUpdate(String statement, Map<String, Object> params) {
        return sqlSession.update(statement, params);
    }

    public Long xmlInsert(String statement, Object... args) {
        Object v = sqlSession.selectOne(statement, positional(args));
        return toLongId(v);
    }

    public Long xmlInsert(String statement, Map<String, Object> params) {
        Object v = sqlSession.selectOne(statement, params);
        return toLongId(v);
    }

    private static Long toLongId(Object v) {
        Long id = v instanceof Number ? ((Number) v).longValue() : null;
        if (id == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "写入失败");
        }
        return id;
    }

    @SuppressWarnings("unchecked")
    public <T> T xmlScalar(String statement, Class<T> type, Object... args) {
        Object v = sqlSession.selectOne(statement, positional(args));
        if (v == null) {
            return null;
        }
        if (type.isInstance(v)) {
            return (T) v;
        }
        if (type == Long.class) {
            return (T) Long.valueOf(((Number) v).longValue());
        }
        if (type == Integer.class) {
            return (T) Integer.valueOf(((Number) v).intValue());
        }
        if (type == String.class) {
            return (T) String.valueOf(v);
        }
        return (T) v;
    }

    public Map<String, Object> pageXml(String countStatement, String listStatement, Map<String, Object> params,
                                       Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 100);
        Map<String, Object> q = new LinkedHashMap<>();
        if (params != null) {
            q.putAll(params);
        }
        long total = xmlCount(countStatement, q);
        q.put("limit", ps);
        q.put("offset", (long) (pn - 1) * ps);
        return pageResult(xmlList(listStatement, q), total, pn, ps);
    }

    private static Map<String, Object> pageResult(List<Map<String, Object>> list, long total, int pn, int ps) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", list);
        out.put("total", total);
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("hasMore", (long) pn * ps < total);
        return out;
    }

    public static String str(Map<String, Object> m, String key) {
        if (m == null || m.get(key) == null) {
            return null;
        }
        String s = String.valueOf(m.get(key)).trim();
        return s.isEmpty() ? null : s;
    }

    public static String strOr(Map<String, Object> m, String key, String fallback) {
        String s = str(m, key);
        return s == null ? fallback : s;
    }

    public static Integer intVal(Map<String, Object> m, String key) {
        String s = str(m, key);
        if (s == null) {
            return null;
        }
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, key + " 必须是整数");
        }
    }

    public static int intVal(Map<String, Object> m, String key, int fallback) {
        Integer v = intVal(m, key);
        return v == null ? fallback : v;
    }

    public static Long longVal(Map<String, Object> m, String key) {
        String s = str(m, key);
        if (s == null) {
            return null;
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, key + " 必须是数字");
        }
    }

    public static Long longVal(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public boolean boolVal(Map<String, Object> m, String key, boolean fallback) {
        String s = str(m, key);
        if (s == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    public static String require(Map<String, Object> m, String key, String label) {
        String s = str(m, key);
        if (s == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + " 不能为空");
        }
        return s;
    }

    public static String toJson(Object o) {
        try {
            return OM.writeValueAsString(o == null ? new LinkedHashMap<>() : o);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "JSON 参数不合法");
        }
    }

    public static Object parseJsonOrRaw(String json) {
        if (json == null) {
            return null;
        }
        return json;
    }

    public String maskCipher(String cipher) {
        if (cipher == null || cipher.isEmpty()) {
            return "";
        }
        try {
            return CryptoService.maskPhone(cryptoService.decrypt(cipher));
        } catch (Exception e) {
            return "";
        }
    }

    public String decryptCipher(String cipher) {
        if (cipher == null || cipher.isEmpty()) {
            return "";
        }
        try {
            return cryptoService.decrypt(cipher);
        } catch (Exception e) {
            return "";
        }
    }

    /** 写入敏感导出等操作审计（sys_operation_log），失败不影响主流程 */
    public void audit(String action, String detail) {
        try {
            Long adminId = UserContext.requireUserId();
            String adminName = xmlScalar("admin.trade.audit_1", String.class, adminId);
            xmlUpdate("admin.trade.audit_2", adminId, adminName, truncate(action, 100), truncate(detail, 255));
        } catch (Exception ignored) {
        }
    }

    public static String ip(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xff)) {
            int idx = xff.indexOf(',');
            return (idx > 0 ? xff.substring(0, idx) : xff).trim();
        }
        return request.getRemoteAddr();
    }

    public static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static Object convert(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof PGobject) {
            PGobject pg = (PGobject) v;
            String type = pg.getType();
            String val = pg.getValue();
            if (val != null && type != null && (type.equals("json") || type.equals("jsonb"))) {
                try {
                    return OM.readValue(val, Object.class);
                } catch (Exception ignored) {
                    return val;
                }
            }
            return val;
        }
        if (v instanceof Timestamp) {
            return ((Timestamp) v).toLocalDateTime().format(DT);
        }
        if (v instanceof OffsetDateTime) {
            return ((OffsetDateTime) v).format(DT);
        }
        if (v instanceof LocalDateTime) {
            return ((LocalDateTime) v).format(DT);
        }
        if (v instanceof java.sql.Date) {
            return ((java.sql.Date) v).toLocalDate().format(D);
        }
        if (v instanceof LocalDate) {
            return ((LocalDate) v).format(D);
        }
        return v;
    }

    public static String camel(String name) {
        String lower = name.toLowerCase();
        StringBuilder sb = new StringBuilder();
        boolean up = false;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c == '_') {
                up = true;
            } else if (up) {
                sb.append(Character.toUpperCase(c));
                up = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static List<Map<String, Object>> tree(List<Map<String, Object>> flat, String idKey, String parentKey, String childrenKey) {
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> row : flat) {
            Long id = longVal(row.get(idKey));
            if (id != null) {
                byId.put(id, row);
            }
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> row : flat) {
            Long pid = longVal(row.get(parentKey));
            if (pid == null || pid == 0 || !byId.containsKey(pid)) {
                roots.add(row);
            } else {
                Map<String, Object> parent = byId.get(pid);
                Object ch = parent.get(childrenKey);
                if (!(ch instanceof Collection)) {
                    ch = new ArrayList<Map<String, Object>>();
                    parent.put(childrenKey, ch);
                }
                @SuppressWarnings("unchecked")
                Collection<Map<String, Object>> list = (Collection<Map<String, Object>>) ch;
                list.add(row);
            }
        }
        return roots;
    }
}
