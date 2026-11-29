package lab.oc;

/**
 * Ops service base class (teaching mock).
 * preProcess runs BEFORE the status change and can block it.
 * postProcess runs AFTER the deal is saved (send messages, confirms, feeds).
 */
public abstract class AbstractTradeProcessListener {
    public PreProcessResult preProcess(Context context, EnumTranStatus targetStatus, Transaction tran) {
        return PreProcessResult.succeeded();
    }
    public void postProcess(Session session, EnumTranStatus newStatus, Transaction tran) { }
}
