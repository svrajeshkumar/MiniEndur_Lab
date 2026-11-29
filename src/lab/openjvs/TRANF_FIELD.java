package lab.openjvs;

/** Transaction fields exposed by the lab (subset). Each maps to an ab_tran column. */
public enum TRANF_FIELD {
    TRANF_TRAN_NUM("tran_num"), TRANF_DEAL_TRACKING_NUM("deal_tracking_num"), TRANF_INS_NUM("ins_num"),
    TRANF_VERSION_NUM("version_number"), TRANF_TRAN_STATUS("tran_status"), TRANF_TOOLSET("toolset"),
    TRANF_INS_TYPE("ins_type"), TRANF_BUY_SELL("buy_sell"), TRANF_INTERNAL_BUNIT("internal_bunit"),
    TRANF_EXTERNAL_BUNIT("external_bunit"), TRANF_INTERNAL_PORTFOLIO("internal_portfolio"),
    TRANF_TRADE_DATE("trade_date"), TRANF_START_DATE("start_date"), TRANF_END_DATE("end_date"),
    TRANF_POSITION("position"), TRANF_PRICE("price"), TRANF_CURRENCY("currency"),
    TRANF_UNIT("unit"), TRANF_LOCATION("location"), TRANF_TRADER("trader");

    private final String column;
    TRANF_FIELD(String column) { this.column = column; }
    public String column() { return column; }
}
