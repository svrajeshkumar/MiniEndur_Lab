package lab.openjvs;

/** Script exit helpers. In the lab, failing a script throws so the runner can report it. */
public final class Util {
    private Util() {}
    public static void exitSucceed() { /* normal return */ }
    public static void exitFail(String reason) throws OException { throw new OException("Script failed: " + reason); }
    public static String getEnvVariable(String name) { String v = System.getenv(name); return v == null ? "" : v; }
}
