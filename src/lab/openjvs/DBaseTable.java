package lab.openjvs;

import minendur.db.Database;
import minendur.db.MiniSql;

/** Run SQL against the MiniEndur database and load the result into a Table. */
public final class DBaseTable {
    private DBaseTable() {}
    /** Clears 'out' and fills it with the query result. Returns 1 (OLF_RETURN_SUCCEED style). */
    public static int execISql(Table out, String sql) throws OException {
        Table result = MiniSql.run(Database.get(), sql);
        try {
            out.clearRows();
            out.select(result, columnsOf(result), "");
        } finally {
            result.destroy();
        }
        return 1;
    }
    private static String columnsOf(Table t) {
        StringBuilder sb = new StringBuilder();
        for (int c = 1; c <= t.getNumCols(); c++) { if (c > 1) sb.append(", "); sb.append(t.getColName(c)); }
        return sb.toString();
    }
}
