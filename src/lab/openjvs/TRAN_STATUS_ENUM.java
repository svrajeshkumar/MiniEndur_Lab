package lab.openjvs;

/** Transaction statuses used in the lab (simplified). */
public enum TRAN_STATUS_ENUM {
    TRAN_STATUS_NEW, TRAN_STATUS_PENDING, TRAN_STATUS_VALIDATED,
    TRAN_STATUS_AMENDED, TRAN_STATUS_CANCELLED, TRAN_STATUS_MATURED;

    /** "TRAN_STATUS_VALIDATED" -> "Validated" (how it's stored in ab_tran.tran_status). */
    public String label() {
        String s = name().substring("TRAN_STATUS_".length()).toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    public static TRAN_STATUS_ENUM fromLabel(String l) {
        for (TRAN_STATUS_ENUM e : values()) if (e.label().equalsIgnoreCase(l)) return e;
        throw new IllegalArgumentException("Unknown status " + l);
    }
}
