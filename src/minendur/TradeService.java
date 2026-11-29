package minendur;

import lab.openjvs.OException;
import lab.openjvs.Table;
import minendur.db.Database;

import java.time.LocalDate;
import java.util.*;

/**
 * The "engine" behind both API styles: books, amends and processes deals in ab_tran,
 * keeping the Endur-style identity rules:
 *   deal_tracking_num  = the business deal, never changes
 *   tran_num           = one VERSION of the deal, new on every amendment
 *   ins_num            = the instrument the deal points to
 * Before any status change, registered ops-service rules run (pre-process).
 */
public final class TradeService {
    private TradeService() {}

    /** A pre-process rule: return null to allow, or a reason to block. */
    public interface PreProcessRule {
        String name();
        String check(Map<String, Object> deal, String targetStatus);
    }
    /** A post-process rule: runs after the deal is saved. */
    public interface PostProcessRule {
        String name();
        void after(Map<String, Object> deal, String newStatus);
    }

    private static final List<PreProcessRule> PRE = new ArrayList<>();
    private static final List<PostProcessRule> POST = new ArrayList<>();
    public static void register(PreProcessRule r) { PRE.add(r); }
    public static void register(PostProcessRule r) { POST.add(r); }
    public static void clearRules() { PRE.clear(); POST.clear(); }

    private static Table abTran() throws OException { return Database.get().table("ab_tran"); }

    /** Read one version (tran_num) as a map of column -> value. */
    public static Map<String, Object> load(int tranNum) throws OException {
        Table t = abTran();
        int r = t.findRow("tran_num", tranNum);
        if (r < 0) throw new OException("tran_num " + tranNum + " not found");
        return rowToMap(t, r);
    }

    /** Current version of a deal. */
    public static Map<String, Object> loadCurrent(int dealNum) throws OException {
        Table t = abTran();
        for (int r = 1; r <= t.getNumRows(); r++)
            if (t.getInt("deal_tracking_num", r) == dealNum && t.getInt("current_flag", r) == 1) return rowToMap(t, r);
        throw new OException("No current version for deal " + dealNum);
    }

    /** Book a brand-new deal. Returns the new tran_num. */
    public static int book(Map<String, Object> fields, String status) throws OException {
        Database db = Database.get();
        Map<String, Object> deal = new LinkedHashMap<>(fields);
        int tranNum = db.nextId("ab_tran", "tran_num");
        deal.put("tran_num", tranNum);
        deal.put("deal_tracking_num", tranNum);          // first version: deal num = tran num
        deal.putIfAbsent("ins_num", db.nextId("ab_tran", "ins_num"));
        deal.put("version_number", 1);
        deal.put("current_flag", 1);
        deal.putIfAbsent("trade_date", LocalDate.now().toString());
        runPre(deal, status);
        deal.put("tran_status", status);
        insert(deal);
        db.save("ab_tran");
        runPost(deal, status);
        return tranNum;
    }

    /** Amend a deal: old version -> Amended, new version (new tran_num) becomes current. */
    public static int amend(int dealNum, Map<String, Object> changes, String status) throws OException {
        Database db = Database.get();
        Table t = abTran();
        Map<String, Object> cur = loadCurrent(dealNum);
        if ("Cancelled".equals(cur.get("tran_status"))) throw new OException("Deal " + dealNum + " is cancelled; cannot amend");
        Map<String, Object> next = new LinkedHashMap<>(cur);
        next.putAll(changes);
        int newTran = db.nextId("ab_tran", "tran_num");
        next.put("tran_num", newTran);
        next.put("version_number", ((Number) cur.get("version_number")).intValue() + 1);
        next.put("current_flag", 1);
        runPre(next, status);
        int oldRow = t.findRow("tran_num", cur.get("tran_num"));
        t.setString("tran_status", oldRow, "Amended");
        t.setInt("current_flag", oldRow, 0);
        next.put("tran_status", status);
        insert(next);
        db.save("ab_tran");
        runPost(next, status);
        return newTran;
    }

    /** Change status of the current version in place (e.g. New -> Validated). */
    public static void process(int tranNum, String status) throws OException {
        Table t = abTran();
        int r = t.findRow("tran_num", tranNum);
        if (r < 0) throw new OException("tran_num " + tranNum + " not found");
        if (t.getInt("current_flag", r) != 1) throw new OException("tran_num " + tranNum + " is a historical version; process the current one");
        Map<String, Object> deal = rowToMap(t, r);
        runPre(deal, status);
        t.setString("tran_status", r, status);
        Database.get().save("ab_tran");
        deal.put("tran_status", status);
        runPost(deal, status);
    }

    private static void runPre(Map<String, Object> deal, String status) throws OException {
        for (PreProcessRule rule : PRE) {
            String reason = rule.check(Collections.unmodifiableMap(deal), status);
            if (reason != null) throw new OException("BLOCKED by ops service '" + rule.name() + "': " + reason);
        }
    }
    private static void runPost(Map<String, Object> deal, String status) {
        for (PostProcessRule rule : POST) {
            try { rule.after(Collections.unmodifiableMap(deal), status); }
            catch (RuntimeException e) { System.out.println("Post-process '" + rule.name() + "' failed: " + e.getMessage()); }
        }
    }
    private static void insert(Map<String, Object> deal) throws OException {
        Table t = abTran();
        int r = t.addRow();
        for (Map.Entry<String, Object> e : deal.entrySet())
            if (t.getColNum(e.getKey()) > 0) t.set(e.getKey(), r, e.getValue());
    }
    private static Map<String, Object> rowToMap(Table t, int r) throws OException {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int c = 1; c <= t.getNumCols(); c++) m.put(t.getColName(c), t.get(t.getColName(c), r));
        return m;
    }
}
