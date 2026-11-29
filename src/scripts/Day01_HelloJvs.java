package scripts;

import lab.openjvs.*;

/**
 * DAY 1 - Your first OpenJVS-style script.
 * Lists every CURRENT, VALIDATED MWh deal and totals the signed position by portfolio.
 * (Never add MWh and therms together - filter or convert units first.)
 * Interview tip: notice the try/finally - every Table you create, you destroy.
 */
public class Day01_HelloJvs implements IScript {

    @Override
    public void execute(IContainerContext context) throws OException {
        OConsole.print("Hello from OpenJVS! Loading validated MWh deals...");

        Table deals = Table.tableNew("validated_deals");
        Table byPortfolio = null;
        try {
            DBaseTable.execISql(deals,
                "SELECT deal_tracking_num, tran_num, ins_type, buy_sell, internal_portfolio, position, unit, price " +
                "FROM ab_tran WHERE current_flag = 1 AND tran_status = 'Validated' AND unit = 'MWh' ORDER BY deal_tracking_num");

            OConsole.print("Found " + deals.getNumRows() + " validated deals");
            deals.viewTable();

            // Rows are 1-based in OpenJVS
            for (int row = 1; row <= deals.getNumRows(); row++) {
                if (deals.getString("buy_sell", row).equals("Sell"))
                    deals.setDouble("position", row, -deals.getDouble("position", row));   // sign the position
            }
            byPortfolio = deals.groupSum("internal_portfolio", "position");
            byPortfolio.viewTable();
        } finally {
            deals.destroy();
            if (byPortfolio != null) byPortfolio.destroy();
        }
        Util.exitSucceed();
    }
}
