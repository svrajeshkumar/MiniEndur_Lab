package lab.oc;

import lab.openjvs.OException;
import minendur.TradeService;
import java.util.LinkedHashMap;
import java.util.Map;

/** Factory for trading objects (teaching mock). */
public class TradingFactory {
    TradingFactory() {}
    public Transaction retrieveTransactionById(int tranNum) {
        try { return new Transaction(new LinkedHashMap<>(TradeService.load(tranNum)), false); }
        catch (OException e) { throw new RuntimeException(e.getMessage(), e); }
    }
    public Transaction retrieveTransactionByDeal(int dealNum) {
        try { return new Transaction(new LinkedHashMap<>(TradeService.loadCurrent(dealNum)), false); }
        catch (OException e) { throw new RuntimeException(e.getMessage(), e); }
    }
    public Transaction createTransaction(String toolset, String insType) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("toolset", toolset); m.put("ins_type", insType);
        return new Transaction(m, true);
    }
}
