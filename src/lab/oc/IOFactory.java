package lab.oc;

import lab.oc.table.Table;
import lab.openjvs.OException;
import minendur.db.Database;
import minendur.db.MiniSql;

/** Database access through the session (teaching mock). */
public class IOFactory {
    IOFactory() {}
    public Table runSQL(String sql) {
        try { return new Table(MiniSql.run(Database.get(), sql)); }
        catch (OException e) { throw new RuntimeException(e.getMessage(), e); }
    }
}
