package lab.oc;

import minendur.TradeService;
import java.util.LinkedHashMap;
import java.util.Map;

/** In real Endur you configure ops services in Services Manager. In the lab you register them here. */
public final class OpsServiceRegistry {
    private OpsServiceRegistry() {}
    public static void register(AbstractTradeProcessListener l) {
        String name = l.getClass().getSimpleName();
        TradeService.register(new TradeService.PreProcessRule() {
            public String name() { return name; }
            public String check(Map<String, Object> deal, String target) {
                PreProcessResult r = l.preProcess(new Context(name), EnumTranStatus.of(target),
                        new Transaction(new LinkedHashMap<>(deal), false));
                return r.isSuccessful() ? null : r.getReason();
            }
        });
        TradeService.register(new TradeService.PostProcessRule() {
            public String name() { return name; }
            public void after(Map<String, Object> deal, String status) {
                l.postProcess(new Session(), EnumTranStatus.of(status), new Transaction(new LinkedHashMap<>(deal), false));
            }
        });
    }
}
