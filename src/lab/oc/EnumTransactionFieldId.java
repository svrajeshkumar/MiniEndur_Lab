package lab.oc;

/** Transaction field ids (subset), each mapped to an ab_tran column in the lab. */
public enum EnumTransactionFieldId {
    TransactionId("tran_num"), DealTrackingId("deal_tracking_num"), InstrumentId("ins_num"),
    VersionNumber("version_number"), TransactionStatus("tran_status"), Toolset("toolset"),
    InstrumentType("ins_type"), BuySell("buy_sell"), InternalBusinessUnit("internal_bunit"),
    ExternalBusinessUnit("external_bunit"), InternalPortfolio("internal_portfolio"),
    TradeDate("trade_date"), StartDate("start_date"), MaturityDate("end_date"),
    Position("position"), Price("price"), Currency("currency"), Unit("unit"),
    Location("location"), Trader("trader");

    private final String column;
    EnumTransactionFieldId(String c) { this.column = c; }
    public String column() { return column; }
}
