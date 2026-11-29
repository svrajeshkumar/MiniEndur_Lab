package scripts;

import lab.oc.*;

/**
 * DAY 26 preview - a pre-process ops service that blocks oversized power deals.
 * Register it, then try to book a 5,000 MWh deal from the MiniEndur menu.
 */
@ScriptCategory({ EnumScriptCategory.OpsSvcTrade })
public class OpsSvc_VolumeLimit extends AbstractTradeProcessListener {
    private static final double MAX_MWH = 2000;

    @Override
    public PreProcessResult preProcess(Context context, EnumTranStatus target, Transaction tran) {
        if (!tran.getValueAsString(EnumTransactionFieldId.InstrumentType).startsWith("PWR")) return PreProcessResult.succeeded();
        double mwh = tran.getValueAsDouble(EnumTransactionFieldId.Position);
        if (mwh > MAX_MWH)
            return PreProcessResult.failed(String.format("Position %,.0f MWh exceeds desk limit %,.0f MWh", mwh, MAX_MWH));
        return PreProcessResult.succeeded();
    }

    @Override
    public void postProcess(Session session, EnumTranStatus status, Transaction tran) {
        session.logInfo("POST: deal " + tran.getDealTrackingId() + " now " + status + " -> would publish trade event to downstream systems");
    }
}
