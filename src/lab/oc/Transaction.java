package lab.oc;

import lab.openjvs.OException;
import minendur.TradeService;
import java.util.LinkedHashMap;
import java.util.Map;

/** OpenComponents-style Transaction (teaching mock). AutoCloseable. */
public class Transaction implements AutoCloseable {
    private final Map<String, Object> data;
    private final boolean isNew;

    Transaction(Map<String, Object> data, boolean isNew) { this.data = data; this.isNew = isNew; }

    public int getTransactionId() { return num("tran_num"); }
    public int getDealTrackingId() { return num("deal_tracking_num"); }
    public EnumTranStatus getTransactionStatus() {
        Object s = data.get("tran_status");
        return s == null ? EnumTranStatus.New : EnumTranStatus.of(s.toString());
    }

    public String getValueAsString(EnumTransactionFieldId f) {
        Object v = data.get(f.column());
        if (v == null) return "";
        if (v instanceof Double && (Double) v == Math.rint((Double) v)) return String.valueOf(((Double) v).longValue());
        return v.toString();
    }
    public double getValueAsDouble(EnumTransactionFieldId f) {
        String s = getValueAsString(f);
        return s.isEmpty() ? 0.0 : Double.parseDouble(s);
    }
    public void setValue(EnumTransactionFieldId f, Object value) {
        if (f == EnumTransactionFieldId.TransactionId || f == EnumTransactionFieldId.DealTrackingId)
            throw new IllegalStateException(f + " is read-only");
        data.put(f.column(), value);
    }

    /** Process to a status. New deals are booked; existing ones are amended into a new version. */
    public void process(EnumTranStatus status) {
        try {
            int tn;
            if (isNew && data.get("tran_num") == null) tn = TradeService.book(data, status.name());
            else if (status.name().equals(data.get("tran_status"))) {
                Map<String, Object> ch = new LinkedHashMap<>(data);
                ch.remove("tran_num"); ch.remove("version_number"); ch.remove("tran_status"); ch.remove("current_flag");
                tn = TradeService.amend(getDealTrackingId(), ch, status.name());
            } else { TradeService.process(getTransactionId(), status.name()); tn = getTransactionId(); }
            data.clear(); data.putAll(TradeService.load(tn));
        } catch (OException e) {
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    Map<String, Object> raw() { return data; }
    private int num(String c) { Object v = data.get(c); return v == null ? 0 : ((Number) v).intValue(); }
    @Override public void close() { /* resources released */ }
    public void dispose() { close(); }
}
