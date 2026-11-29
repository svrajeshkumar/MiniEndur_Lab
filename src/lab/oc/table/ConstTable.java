package lab.oc.table;

/** Read-only view of a table (scripts receive their arguments as a ConstTable). */
public interface ConstTable {
    int getRowCount();
    int getColumnCount();
    String getColumnName(int idx);
    int getInt(String col, int row);
    double getDouble(String col, int row);
    String getString(String col, int row);
}
