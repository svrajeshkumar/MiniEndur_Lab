package minendur;

import lab.oc.AbstractGenericScript;
import lab.oc.Context;
import lab.oc.table.ConstTable;
import lab.openjvs.*;

/** Runs a script class the way the Endur engine would: build the context, call execute, report. */
public final class ScriptRunner {
    private ScriptRunner() {}

    public static void run(String className) {
        String fqcn = className.contains(".") ? className : "scripts." + className;
        System.out.println("\n>>> Running script " + fqcn);
        long t0 = System.currentTimeMillis();
        try { minendur.db.Database.get(); } catch (OException e) { System.out.println("<<< " + e.getMessage()); return; }
        int liveBefore = Table.getLiveTableCount();
        try {
            Object script = Class.forName(fqcn).getDeclaredConstructor().newInstance();
            if (script instanceof IScript) {
                Table argt = Table.tableNew("argt"), returnt = Table.tableNew("returnt");
                try {
                    ((IScript) script).execute(new IContainerContext() {
                        public Table getArgumentsTable() { return argt; }
                        public Table getReturnTable() { return returnt; }
                    });
                } finally { argt.destroy(); returnt.destroy(); }
            } else if (script instanceof AbstractGenericScript) {
                lab.oc.table.Table empty = new lab.oc.table.Table(Table.tableNew("args"));
                try (empty; lab.oc.table.Table out = ((AbstractGenericScript) script).execute(new Context(fqcn), empty)) {
                    if (out != null) out.print();
                }
            } else {
                System.out.println("Not a script: implement IScript (OpenJVS) or extend AbstractGenericScript (OC).");
                return;
            }
            System.out.printf("<<< SUCCEEDED in %d ms%n", System.currentTimeMillis() - t0);
        } catch (ClassNotFoundException e) {
            System.out.println("<<< Script class not found: " + fqcn);
        } catch (Exception e) {
            Throwable c = e.getCause() != null && e instanceof java.lang.reflect.InvocationTargetException ? e.getCause() : e;
            System.out.println("<<< FAILED: " + c.getMessage());
        }
        int leaked = Table.getLiveTableCount() - liveBefore;
        if (leaked > 0) System.out.println("!!! WARNING: " + leaked + " Table(s) not destroyed (memory leak in real OpenJVS)");
    }
}
