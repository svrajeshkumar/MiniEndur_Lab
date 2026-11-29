package scripts;

import lab.oc.*;
import lab.oc.table.ConstTable;
import lab.oc.table.Table;

/**
 * DAY 3 preview - amend a deal and watch tran_num change while deal_tracking_num stays.
 */
@ScriptCategory({ EnumScriptCategory.Generic })
public class Day03_DealVsTranNum extends AbstractGenericScript {
    @Override
    public Table execute(Context context, ConstTable args) {
        int deal = 1001;
        try (Transaction t = context.getTradingFactory().retrieveTransactionByDeal(deal)) {
            context.logInfo("BEFORE: deal " + t.getDealTrackingId() + " tran " + t.getTransactionId()
                    + " price " + t.getValueAsString(EnumTransactionFieldId.Price));
            t.setValue(EnumTransactionFieldId.Price, 93.10);
            t.process(EnumTranStatus.Validated);           // same status => amendment => new version
            context.logInfo("AFTER : deal " + t.getDealTrackingId() + " tran " + t.getTransactionId()
                    + " price " + t.getValueAsString(EnumTransactionFieldId.Price));
        }
        return context.getIOFactory().runSQL(
            "SELECT deal_tracking_num, tran_num, version_number, current_flag, tran_status, price FROM ab_tran " +
            "WHERE deal_tracking_num = " + deal + " ORDER BY tran_num");
    }
}
