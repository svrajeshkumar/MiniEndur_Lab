package lab.openjvs;

import java.util.*;

/**
 * Learning mock of an OpenJVS-style Table.
 * NOT vendor code: a clean-room teaching model of the concepts
 * (typed columns, 1-based rows, set-based select, explicit destroy()).
 */
public class Table {
    private final String name;
    private final List<String> colNames = new ArrayList<>();
    private final List<COL_TYPE_ENUM> colTypes = new ArrayList<>();
    private final List<Object[]> rows = new ArrayList<>();
    private boolean destroyed = false;
    private static int liveTables = 0;

    private Table(String name) { this.name = name; liveTables++; }

    /** Like the real API, tables are created through a factory method. */
    public static Table tableNew(String name) { return new Table(name); }
    public static Table tableNew() { return new Table("unnamed"); }
    public static int getLiveTableCount() { return liveTables; }

    public String getTableName() { return name; }

    // ---------- columns ----------
    public void addCol(String col, COL_TYPE_ENUM type) throws OException {
        check();
        if (getColNum(col) > 0) throw new OException("Column already exists: " + col);
        colNames.add(col); colTypes.add(type);
        for (int i = 0; i < rows.size(); i++) rows.set(i, Arrays.copyOf(rows.get(i), colNames.size()));
    }
    public int getNumCols() { return colNames.size(); }
    public String getColName(int colNum) { return colNames.get(colNum - 1); }
    public COL_TYPE_ENUM getColType(int colNum) { return colTypes.get(colNum - 1); }
    /** 1-based column number, or -1 if not found (same convention you'll meet in Endur). */
    public int getColNum(String col) {
        for (int i = 0; i < colNames.size(); i++) if (colNames.get(i).equalsIgnoreCase(col)) return i + 1;
        return -1;
    }

    // ---------- rows ----------
    public int addRow() throws OException { check(); rows.add(new Object[colNames.size()]); return rows.size(); }
    public int getNumRows() { return rows.size(); }
    public void delRow(int row) throws OException { check(); rows.remove(row - 1); }
    public void clearRows() { rows.clear(); }

    // ---------- getters / setters (column name or number, row is 1-based) ----------
    public int getInt(String col, int row) throws OException { Object v = get(col, row); return v == null ? 0 : ((Number) v).intValue(); }
    public double getDouble(String col, int row) throws OException { Object v = get(col, row); return v == null ? 0.0 : ((Number) v).doubleValue(); }
    public String getString(String col, int row) throws OException { Object v = get(col, row); return v == null ? "" : v.toString(); }
    public void setInt(String col, int row, int v) throws OException { set(col, row, v); }
    public void setDouble(String col, int row, double v) throws OException { set(col, row, v); }
    public void setString(String col, int row, String v) throws OException { set(col, row, v); }

    public Object get(String col, int row) throws OException {
        check();
        int c = colOrFail(col);
        if (row < 1 || row > rows.size()) throw new OException("Row " + row + " out of range 1.." + rows.size() + " in table " + name);
        return rows.get(row - 1)[c - 1];
    }
    public void set(String col, int row, Object v) throws OException {
        check();
        int c = colOrFail(col);
        if (row < 1 || row > rows.size()) throw new OException("Row " + row + " out of range in table " + name);
        rows.get(row - 1)[c - 1] = coerce(colTypes.get(c - 1), v);
    }

    /** Find first row where col == value (1-based), or -1. */
    public int findRow(String col, Object value) throws OException {
        int c = colOrFail(col);
        for (int i = 0; i < rows.size(); i++) if (Objects.equals(String.valueOf(rows.get(i)[c - 1]), String.valueOf(value))) return i + 1;
        return -1;
    }

    // ---------- set-based operations ----------
    /**
     * OpenJVS-style select: copy columns from source into this table,
     * matching on one key.  where example: "deal_tracking_num EQ $deal_tracking_num"
     * (left side = column in THIS table, right side after $ = column in SOURCE).
     * Columns spec: "col1, col2, col3(alias)".  Missing columns are added.
     * If this table has no rows, every source row is copied (where may be "").
     */
    public void select(Table source, String cols, String where) throws OException {
        check(); source.check();
        String[][] map = parseCols(cols);
        for (String[] m : map) if (getColNum(m[1]) < 0) addCol(m[1], source.getColType(source.colOrFail(m[0])));
        if (rows.isEmpty() || where == null || where.isBlank()) {
            for (int r = 1; r <= source.getNumRows(); r++) {
                int nr = addRow();
                for (String[] m : map) set(m[1], nr, source.get(m[0], r));
            }
            return;
        }
        String[] w = where.trim().split("\\s+");
        if (w.length != 3 || !w[1].equalsIgnoreCase("EQ") || !w[2].startsWith("$"))
            throw new OException("Mock supports where of the form 'mycol EQ $srccol', got: " + where);
        String myKey = w[0], srcKey = w[2].substring(1);
        Map<String, Integer> index = new HashMap<>();
        for (int r = source.getNumRows(); r >= 1; r--) index.put(String.valueOf(source.get(srcKey, r)), r);
        for (int r = 1; r <= getNumRows(); r++) {
            Integer sr = index.get(String.valueOf(get(myKey, r)));
            if (sr != null) for (String[] m : map) set(m[1], r, source.get(m[0], sr));
        }
    }

    /** Sort ascending by one column. */
    public void sortCol(String col) throws OException { sortCol(col, true); }
    public void sortCol(String col, boolean ascending) throws OException {
        int c = colOrFail(col) - 1;
        Comparator<Object[]> cmp = (a, b) -> compare(a[c], b[c]);
        rows.sort(ascending ? cmp : cmp.reversed());
    }

    /** Group-by-sum helper: returns NEW table (caller must destroy it). */
    public Table groupSum(String groupCol, String sumCol) throws OException {
        Map<String, Double> agg = new TreeMap<>();
        for (int r = 1; r <= getNumRows(); r++) agg.merge(getString(groupCol, r), getDouble(sumCol, r), Double::sum);
        Table out = tableNew(name + "_by_" + groupCol);
        out.addCol(groupCol, COL_TYPE_ENUM.COL_STRING);
        out.addCol("total_" + sumCol, COL_TYPE_ENUM.COL_DOUBLE);
        for (Map.Entry<String, Double> e : agg.entrySet()) {
            int r = out.addRow(); out.setString(groupCol, r, e.getKey()); out.setDouble("total_" + sumCol, r, e.getValue());
        }
        return out;
    }

    public Table copyTable() throws OException {
        Table t = tableNew(name + "_copy");
        for (int c = 0; c < colNames.size(); c++) t.addCol(colNames.get(c), colTypes.get(c));
        for (Object[] r : rows) t.rows.add(r.clone());
        return t;
    }

    /** Pretty-print like a viewTable() popup, but in the console. */
    public void viewTable() {
        int n = colNames.size();
        int[] w = new int[n];
        for (int c = 0; c < n; c++) w[c] = colNames.get(c).length();
        for (Object[] r : rows) for (int c = 0; c < n; c++) w[c] = Math.max(w[c], fmt(r[c]).length());
        StringBuilder sb = new StringBuilder();
        sb.append("\n=== ").append(name).append(" (").append(rows.size()).append(" rows) ===\n");
        line(sb, w);
        for (int c = 0; c < n; c++) sb.append("| ").append(pad(colNames.get(c), w[c])).append(' ');
        sb.append("|\n"); line(sb, w);
        for (Object[] r : rows) {
            for (int c = 0; c < n; c++) sb.append("| ").append(pad(fmt(r[c]), w[c])).append(' ');
            sb.append("|\n");
        }
        line(sb, w);
        System.out.print(sb);
    }

    /** Free the table. In real OpenJVS, forgetting this leaks native memory. */
    public void destroy() { if (!destroyed) { destroyed = true; liveTables--; rows.clear(); } }
    public boolean isDestroyed() { return destroyed; }

    // ---------- internals ----------
    List<Object[]> rawRows() { return rows; }
    private void check() throws OException { if (destroyed) throw new OException("Table '" + name + "' used after destroy()"); }
    private int colOrFail(String col) throws OException {
        int c = getColNum(col);
        if (c < 0) throw new OException("Column '" + col + "' not found in table '" + name + "'. Columns: " + colNames);
        return c;
    }
    private static String[][] parseCols(String cols) {
        String[] parts = cols.split(",");
        String[][] out = new String[parts.length][2];
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            int b = p.indexOf('(');
            if (b > 0) { out[i][0] = p.substring(0, b).trim(); out[i][1] = p.substring(b + 1, p.indexOf(')')).trim(); }
            else { out[i][0] = p; out[i][1] = p; }
        }
        return out;
    }
    static Object coerce(COL_TYPE_ENUM t, Object v) {
        if (v == null) return null;
        String s = v.toString();
        switch (t) {
            case COL_INT: return (v instanceof Number) ? ((Number) v).intValue() : (s.isBlank() ? null : Integer.parseInt(s.trim()));
            case COL_DOUBLE: return (v instanceof Number) ? ((Number) v).doubleValue() : (s.isBlank() ? null : Double.parseDouble(s.trim()));
            default: return s;
        }
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    static int compare(Object a, Object b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        if (a instanceof Number && b instanceof Number) return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
        return a.toString().compareTo(b.toString());
    }
    private static String fmt(Object o) {
        if (o == null) return "";
        if (o instanceof Double) { double d = (Double) o; return d == Math.rint(d) && Math.abs(d) < 1e12 ? String.format("%,.0f", d) : String.format("%,.2f", d); }
        return o.toString();
    }
    private static String pad(String s, int w) { return s + " ".repeat(Math.max(0, w - s.length())); }
    private static void line(StringBuilder sb, int[] w) { for (int x : w) sb.append('+').append("-".repeat(x + 2)); sb.append("+\n"); }
}
