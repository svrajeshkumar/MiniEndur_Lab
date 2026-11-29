package minendur.db;

import lab.openjvs.COL_TYPE_ENUM;
import lab.openjvs.OException;
import lab.openjvs.Table;

import java.util.*;
import java.util.regex.*;

/**
 * A deliberately small SQL engine so the lab needs no external database.
 * Supports:
 *   SELECT [DISTINCT] cols | * | SUM(x) | COUNT(*) [AS alias]
 *   FROM t [alias] [JOIN t2 [alias] ON a.col = b.col]...
 *   [WHERE cond [AND cond]...]   ops: = != <> > < >= <= LIKE IN (...)
 *   [GROUP BY cols] [ORDER BY col [DESC]]
 * Good enough for the Endur-style queries taught in the course.
 */
public final class MiniSql {
    private MiniSql() {}

    private static final Pattern SQL = Pattern.compile(
        "(?is)^\\s*SELECT\\s+(DISTINCT\\s+)?(.+?)\\s+FROM\\s+(.+?)" +
        "(?:\\s+WHERE\\s+(.+?))?(?:\\s+GROUP\\s+BY\\s+(.+?))?(?:\\s+ORDER\\s+BY\\s+(.+?))?\\s*;?\\s*$");

    public static Table run(Database db, String sql) throws OException {
        Matcher m = SQL.matcher(sql.replaceAll("\\s+", " "));
        if (!m.matches()) throw new OException("MiniSql could not parse: " + sql);
        boolean distinct = m.group(1) != null;
        String selectPart = m.group(2), fromPart = m.group(3), wherePart = m.group(4),
               groupPart = m.group(5), orderPart = m.group(6);

        // ---- FROM / JOIN ----
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, COL_TYPE_ENUM> types = new LinkedHashMap<>();
        String[] joinParts = fromPart.split("(?i)\\s+JOIN\\s+");
        String[] first = joinParts[0].trim().split("\\s+");
        Table t0 = db.table(first[0]);
        String a0 = first.length > 1 ? first[first.length - 1] : first[0];
        for (int r = 1; r <= t0.getNumRows(); r++) rows.add(rowMap(t0, r, a0, types));
        for (int j = 1; j < joinParts.length; j++) {
            String[] jp = joinParts[j].split("(?i)\\s+ON\\s+");
            String[] tn = jp[0].trim().split("\\s+");
            Table tj = db.table(tn[0]);
            String aj = tn.length > 1 ? tn[tn.length - 1] : tn[0];
            String[] on = jp[1].split("=");
            String left = on[0].trim().toLowerCase(), right = on[1].trim().toLowerCase();
            String joinedKey, outerKey;
            if (idxHasAlias(left, aj)) { joinedKey = left; outerKey = right; }
            else { joinedKey = right; outerKey = left; }
            // build index on the joined table
            Map<String, List<Map<String, Object>>> idx = new HashMap<>();
            for (int r = 1; r <= tj.getNumRows(); r++) {
                Map<String, Object> rm = rowMap(tj, r, aj, types);
                idx.computeIfAbsent(String.valueOf(rm.get(joinedKey.contains(".") ? joinedKey : joinedKey)), k -> new ArrayList<>()).add(rm);
            }
            List<Map<String, Object>> joined = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                List<Map<String, Object>> hits = idx.get(String.valueOf(row.get(outerKey)));
                if (hits == null) continue;
                for (Map<String, Object> h : hits) {
                    Map<String, Object> merged = new LinkedHashMap<>(row);
                    for (Map.Entry<String, Object> e : h.entrySet()) merged.putIfAbsent(e.getKey(), e.getValue());
                    for (Map.Entry<String, Object> e : h.entrySet()) if (e.getKey().contains(".")) merged.put(e.getKey(), e.getValue());
                    joined.add(merged);
                }
            }
            rows = joined;
        }

        // ---- WHERE ----
        if (wherePart != null) {
            List<String> conds = splitAnd(wherePart);
            List<Map<String, Object>> kept = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                boolean ok = true;
                for (String c : conds) if (!eval(row, c)) { ok = false; break; }
                if (ok) kept.add(row);
            }
            rows = kept;
        }

        // ---- SELECT list ----
        List<String[]> sel = new ArrayList<>(); // {expr, alias}
        if (selectPart.trim().equals("*")) {
            for (String k : t0Cols(t0, a0)) sel.add(new String[]{k, k.substring(k.indexOf('.') + 1)});
        } else {
            for (String s : splitTop(selectPart)) {
                String[] ea = s.trim().split("(?i)\\s+AS\\s+");
                String expr = ea[0].trim();
                String alias = ea.length > 1 ? ea[1].trim() : expr.replaceAll(".*\\.", "").replaceAll("[()*]", "_").replaceAll("_+$", "");
                sel.add(new String[]{expr, alias});
            }
        }
        boolean hasAgg = sel.stream().anyMatch(s -> s[0].toUpperCase().matches("^(SUM|COUNT|MIN|MAX|AVG)\\(.*"));

        Table out = Table.tableNew("query_result");
        List<Object[]> outRows = new ArrayList<>();
        if (hasAgg || groupPart != null) {
            List<String> groupCols = groupPart == null ? List.of() : Arrays.asList(groupPart.split("\\s*,\\s*"));
            Map<List<Object>, List<Map<String, Object>>> groups = new LinkedHashMap<>();
            for (Map<String, Object> row : rows) {
                List<Object> key = new ArrayList<>();
                for (String g : groupCols) key.add(val(row, g.trim()));
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
            }
            if (groups.isEmpty() && groupCols.isEmpty()) groups.put(List.of(), List.of());
            for (List<Map<String, Object>> g : groups.values()) {
                Object[] o = new Object[sel.size()];
                for (int i = 0; i < sel.size(); i++) o[i] = aggregate(g, sel.get(i)[0]);
                outRows.add(o);
            }
        } else {
            for (Map<String, Object> row : rows) {
                Object[] o = new Object[sel.size()];
                for (int i = 0; i < sel.size(); i++) o[i] = val(row, sel.get(i)[0]);
                outRows.add(o);
            }
        }
        if (distinct) {
            Set<List<Object>> seen = new LinkedHashSet<>();
            for (Object[] o : outRows) seen.add(Arrays.asList(o));
            outRows.clear();
            for (List<Object> l : seen) outRows.add(l.toArray());
        }
        // column types
        for (int i = 0; i < sel.size(); i++) {
            String e = sel.get(i)[0];
            COL_TYPE_ENUM t;
            if (e.toUpperCase().startsWith("COUNT(")) t = COL_TYPE_ENUM.COL_INT;
            else if (e.toUpperCase().matches("^(SUM|AVG)\\(.*")) t = COL_TYPE_ENUM.COL_DOUBLE;
            else { String inner = e.replaceAll("(?i)^(MIN|MAX)\\((.*)\\)$", "$2"); t = typeOf(types, inner); }
            out.addCol(sel.get(i)[1], t);
        }
        // ORDER BY
        if (orderPart != null) {
            String[] ob = orderPart.trim().split("\\s+");
            boolean desc = ob.length > 1 && ob[1].equalsIgnoreCase("DESC");
            int idx = -1;
            for (int i = 0; i < sel.size(); i++)
                if (sel.get(i)[1].equalsIgnoreCase(ob[0]) || sel.get(i)[0].equalsIgnoreCase(ob[0])
                    || sel.get(i)[0].replaceAll(".*\\.", "").equalsIgnoreCase(ob[0].replaceAll(".*\\.", ""))) idx = i;
            if (idx < 0) throw new OException("ORDER BY column must be in the SELECT list: " + ob[0]);
            final int fi = idx;
            outRows.sort((x, y) -> { int c = cmp(x[fi], y[fi]); return desc ? -c : c; });
        }
        for (Object[] o : outRows) {
            int r = out.addRow();
            for (int i = 0; i < o.length; i++) out.set(out.getColName(i + 1), r, o[i]);
        }
        return out;
    }

    // ---------------- helpers ----------------
    private static boolean idxHasAlias(String ref, String alias) { return ref.toLowerCase().startsWith(alias.toLowerCase() + "."); }

    private static List<String> t0Cols(Table t, String alias) {
        List<String> l = new ArrayList<>();
        for (int c = 1; c <= t.getNumCols(); c++) l.add(alias + "." + t.getColName(c));
        return l;
    }

    private static Map<String, Object> rowMap(Table t, int r, String alias, Map<String, COL_TYPE_ENUM> types) throws OException {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int c = 1; c <= t.getNumCols(); c++) {
            String col = t.getColName(c).toLowerCase();
            Object v = t.get(col, r);
            m.put(alias.toLowerCase() + "." + col, v);
            m.put(col, v);
            types.putIfAbsent(alias.toLowerCase() + "." + col, t.getColType(c));
            types.putIfAbsent(col, t.getColType(c));
        }
        return m;
    }

    private static COL_TYPE_ENUM typeOf(Map<String, COL_TYPE_ENUM> types, String ref) {
        COL_TYPE_ENUM t = types.get(ref.toLowerCase());
        return t == null ? COL_TYPE_ENUM.COL_STRING : t;
    }

    private static Object val(Map<String, Object> row, String ref) throws OException {
        String k = ref.trim().toLowerCase();
        if (k.startsWith("'") && k.endsWith("'")) return ref.trim().substring(1, ref.trim().length() - 1);
        if (k.matches("-?\\d+(\\.\\d+)?")) return k.contains(".") ? Double.parseDouble(k) : (Object) Integer.parseInt(k);
        if (!row.containsKey(k) && !row.isEmpty()) throw new OException("Unknown column '" + ref + "'");
        return row.get(k);
    }

    private static Object aggregate(List<Map<String, Object>> g, String expr) throws OException {
        String u = expr.toUpperCase();
        if (u.startsWith("COUNT(")) return g.size();
        Matcher m = Pattern.compile("(?i)^(SUM|MIN|MAX|AVG)\\((.+)\\)$").matcher(expr);
        if (m.matches()) {
            String fn = m.group(1).toUpperCase(), col = m.group(2);
            Object best = null; double sum = 0;
            for (Map<String, Object> row : g) {
                Object v = val(row, col);
                if (v instanceof Number) sum += ((Number) v).doubleValue();
                if (best == null || (fn.equals("MIN") && cmp(v, best) < 0) || (fn.equals("MAX") && cmp(v, best) > 0)) best = v;
            }
            switch (fn) { case "SUM": return sum; case "AVG": return g.isEmpty() ? 0.0 : sum / g.size(); default: return best; }
        }
        return g.isEmpty() ? null : val(g.get(0), expr);
    }

    private static final Pattern COND = Pattern.compile("(?is)^\\s*(\\S+)\\s*(<=|>=|<>|!=|=|<|>|NOT\\s+LIKE|LIKE|NOT\\s+IN|IN)\\s*(.+?)\\s*$");

    private static boolean eval(Map<String, Object> row, String cond) throws OException {
        Matcher m = COND.matcher(cond);
        if (!m.matches()) throw new OException("Cannot parse condition: " + cond);
        Object l = val(row, m.group(1));
        String op = m.group(2).toUpperCase().replaceAll("\\s+", " ");
        String rhs = m.group(3).trim();
        if (op.endsWith("IN")) {
            String inner = rhs.replaceAll("^\\(|\\)$", "");
            boolean found = false;
            for (String item : inner.split(",")) if (cmp(l, val(row, item.trim())) == 0) found = true;
            return op.startsWith("NOT") != found;
        }
        Object r = val(row, rhs);
        if (op.endsWith("LIKE")) {
            String regex = Pattern.quote(String.valueOf(r)).replace("%", "\\E.*\\Q").replace("_", "\\E.\\Q");
            boolean match = String.valueOf(l).toLowerCase().matches(regex.toLowerCase());
            return op.startsWith("NOT") != match;
        }
        int c = cmp(l, r);
        switch (op) {
            case "=": return c == 0;
            case "!=": case "<>": return c != 0;
            case ">": return c > 0;
            case "<": return c < 0;
            case ">=": return c >= 0;
            default: return c <= 0;
        }
    }

    private static int cmp(Object a, Object b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        if (a instanceof Number && b instanceof Number) return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
        if (a instanceof Number || b instanceof Number) {
            try { return Double.compare(Double.parseDouble(a.toString()), Double.parseDouble(b.toString())); } catch (NumberFormatException ignored) {}
        }
        return a.toString().compareToIgnoreCase(b.toString());
    }

    private static List<String> splitAnd(String where) {
        List<String> out = new ArrayList<>();
        int depth = 0, start = 0;
        String w = where;
        for (int i = 0; i < w.length(); i++) {
            char ch = w.charAt(i);
            if (ch == '(') depth++;
            else if (ch == ')') depth--;
            else if (depth == 0 && w.regionMatches(true, i, " AND ", 0, 5)) { out.add(w.substring(start, i)); start = i + 5; i += 4; }
        }
        out.add(w.substring(start));
        return out;
    }

    private static List<String> splitTop(String s) {
        List<String> out = new ArrayList<>();
        int depth = 0, start = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '(') depth++;
            else if (ch == ')') depth--;
            else if (ch == ',' && depth == 0) { out.add(s.substring(start, i)); start = i + 1; }
        }
        out.add(s.substring(start));
        return out;
    }
}
