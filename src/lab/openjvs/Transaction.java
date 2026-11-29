package lab.openjvs;

import minendur.TradeService;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OpenJVS-style Transaction (teaching mock).
 *   Transaction t = Transaction.retrieve(tranNum);
 *   String bu = t.getField(TRANF_FIELD.TRANF_INTERNAL_BUNIT);
 *   t.destroy();
 */
public class Transaction {
    private final Map<String, Object> data;
    private final boolean isNew;
    private boolean destroyed;

    private Transaction(Map<String, Object> data, boolean isNew) { this.data = data; this.isNew = isNew; }

    public static Transaction retrieve(int tranNum) throws OException {
        return new Transaction(new LinkedHashMap<>(TradeService.load(tranNum)), false);
    }
    /** Start a new, unsaved deal (like creating from a template). */
    public static Transaction create(String toolset, String insType) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("toolset", toolset); m.put("ins_type", insType);
        return new Transaction(m, true);
    }

    public String getField(TRANF_FIELD f) throws OException {
        check();
        Object v = data.get(f.column());
        return v == null ? "" : (v instanceof Double && (Double) v == Math.rint((Double) v) ? String.valueOf(((Double) v).longValue()) : v.toString());
    }
    public void setField(TRANF_FIELD f, String value) throws OException {
        check();
        if (f == TRANF_FIELD.TRANF_TRAN_NUM || f == TRANF_FIELD.TRANF_DEAL_TRACKING_NUM)
            throw new OException(f + " is assigned by the system and cannot be set");
        data.put(f.column(), value);
    }
    public int getTranNum() { Object v = data.get("tran_num"); return v == null ? 0 : ((Number) v).intValue(); }

    /** Save the deal in a status. New deals are booked; existing ones are amended (new version). */
    public int insertByStatus(TRAN_STATUS_ENUM status) throws OException {
        check();
        if (isNew) {
            int tn = TradeService.book(data, status.label());
            data.putAll(TradeService.load(tn));
            return tn;
        }
        int deal = ((Number) data.get("deal_tracking_num")).intValue();
        Map<String, Object> changes = new LinkedHashMap<>(data);
        changes.remove("tran_num"); changes.remove("version_number"); changes.remove("tran_status"); changes.remove("current_flag");
        int tn = TradeService.amend(deal, changes, status.label());
        data.clear(); data.putAll(TradeService.load(tn));
        return tn;
    }

    public void destroy() { destroyed = true; }
    private void check() throws OException { if (destroyed) throw new OException("Transaction used after destroy()"); }
}
