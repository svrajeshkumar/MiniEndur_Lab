package lab.oc;

import lab.oc.table.ConstTable;
import lab.oc.table.Table;

/** Base class for generic OpenComponents-style scripts. */
public abstract class AbstractGenericScript {
    public abstract Table execute(Context context, ConstTable table);
}
