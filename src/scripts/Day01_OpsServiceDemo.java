package scripts;

import lab.oc.*;
import lab.oc.table.ConstTable;
import lab.oc.table.Table;

/** DAY 1 teaser: register the ops service and try one good and one bad deal. */
@ScriptCategory({ EnumScriptCategory.Generic })
public class Day01_OpsServiceDemo extends AbstractGenericScript {
    @Override
    public Table execute(Context context, ConstTable args) {
        OpsServiceRegistry.register(new OpsSvc_VolumeLimit());
        TradingFactory tf = context.getTradingFactory();
        for (double mwh : new double[] { 744, 5000 }) {
            try (Transaction t = tf.createTransaction("Commodity", "PWR-PHYS-FWD")) {
                t.setValue(EnumTransactionFieldId.BuySell, "Buy");
                t.setValue(EnumTransactionFieldId.InternalBusinessUnit, "NS POWER TRADING - BU");
                t.setValue(EnumTransactionFieldId.ExternalBusinessUnit, "ATLAS POWER - BU");
                t.setValue(EnumTransactionFieldId.InternalPortfolio, "NS_PWR_DE_FLOW");
                t.setValue(EnumTransactionFieldId.Position, mwh);
                t.setValue(EnumTransactionFieldId.Unit, "MWh");
                t.setValue(EnumTransactionFieldId.Price, 90.0);
                t.setValue(EnumTransactionFieldId.Currency, "EUR");
                t.process(EnumTranStatus.Validated);
                context.logInfo("Booked " + mwh + " MWh as deal " + t.getDealTrackingId());
            } catch (RuntimeException e) {
                context.logInfo(e.getMessage());
            }
        }
        return null;
    }
}
