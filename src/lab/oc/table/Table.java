package lab.oc.table;

import lab.openjvs.OException;

/**
 * OpenComponents-style table (teaching mock).
 * Key differences from the OpenJVS Table you will be asked about in interviews:
 *   - rows are 0-based  (OpenJVS rows are 1-based)
 *   - no checked OException on every call (runtime exceptions instead)
 *   - AutoCloseable: use try-with-resources instead of remembering destroy()
 */
public class Table implements ConstTable, AutoCloseable {
    private final lab.openjvs.Table inner;

    public Table(lab.openjvs.Table inner) { this.inner = inner; }

    public int getRowCount() { return inner.getNumRows(); }
    public int getColumnCount() { return inner.getNumCols(); }
    public String getColumnName(int idx) { return inner.getColName(idx + 1); }

    public int getInt(String col, int row) { return call(() -> inner.getInt(col, row + 1)); }
    public double getDouble(String col, int row) { return call(() -> inner.getDouble(col, row + 1)); }
    public String getString(String col, int row) { return call(() -> inner.getString(col, row + 1)); }

    public int addRow() { return call(() -> inner.addRow()) - 1; }
    public void setValue(String col, int row, Object v) { call(() -> { inner.set(col, row + 1, v); return 0; }); }
    public void sort(String col, boolean ascending) { call(() -> { inner.sortCol(col, ascending); return 0; }); }

    /** Pretty-print (handy in the lab console). */
    public String asCsvString() {
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < getColumnCount(); c++) sb.append(c > 0 ? "," : "").append(getColumnName(c));
        sb.append('\n');
        for (int r = 0; r < getRowCount(); r++) {
            for (int c = 0; c < getColumnCount(); c++) sb.append(c > 0 ? "," : "").append(getString(getColumnName(c), r));
            sb.append('\n');
        }
        return sb.toString();
    }
    public void print() { inner.viewTable(); }

    @Override public void close() { inner.destroy(); }
    public void dispose() { close(); }

    interface Call<T> { T run() throws OException; }
    private static <T> T call(Call<T> c) {
        try { return c.run(); } catch (OException e) { throw new RuntimeException(e.getMessage(), e); }
    }
}
