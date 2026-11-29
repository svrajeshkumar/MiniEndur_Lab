package lab.oc;

public enum EnumTranStatus {
    New, Pending, Validated, Amended, Cancelled, Matured;
    public static EnumTranStatus of(String s) { return valueOf(s); }
}
