package scripts;

import lab.oc.*;
import lab.oc.table.ConstTable;
import lab.oc.table.Table;

/**
 * DAY 1 - The same job in OpenComponents style.
 * Compare with Day01_HelloJvs: Session/factories, 0-based rows, try-with-resources.
 */
@ScriptCategory({ EnumScriptCategory.Generic })
public class Day01_HelloOC extends AbstractGenericScript {

    @Override
    public Table execute(Context context, ConstTable args) {
        context.logInfo("Hello from OpenComponents! User = " + context.getUser());

        try (Table deals = context.getIOFactory().runSQL(
                "SELECT deal_tracking_num, tran_status, ins_type, external_bunit, position, unit " +
                "FROM ab_tran WHERE current_flag = 1 AND tran_status = 'Validated'")) {

            context.logInfo("Validated deals: " + deals.getRowCount());
            for (int row = 0; row < deals.getRowCount(); row++) {        // 0-based in OC
                context.logInfo(String.format("  Deal %d  %-13s %-24s %,12.0f %s",
                        deals.getInt("deal_tracking_num", row), deals.getString("ins_type", row),
                        deals.getString("external_bunit", row), deals.getDouble("position", row),
                        deals.getString("unit", row)));
            }
        }

        // Read one deal through the TradingFactory
        try (Transaction tran = context.getTradingFactory().retrieveTransactionByDeal(1003)) {
            context.logInfo("Deal 1003 is now tran_num " + tran.getTransactionId()
                    + " (version " + tran.getValueAsString(EnumTransactionFieldId.VersionNumber)
                    + "), status " + tran.getTransactionStatus());
        }
        return null;
    }
}
