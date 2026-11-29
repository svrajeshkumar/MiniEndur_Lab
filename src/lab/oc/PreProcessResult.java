package lab.oc;

public final class PreProcessResult {
    private final boolean ok; private final String reason;
    private PreProcessResult(boolean ok, String reason) { this.ok = ok; this.reason = reason; }
    public static PreProcessResult succeeded() { return new PreProcessResult(true, null); }
    public static PreProcessResult failed(String reason) { return new PreProcessResult(false, reason); }
    public boolean isSuccessful() { return ok; }
    public String getReason() { return reason; }
}
