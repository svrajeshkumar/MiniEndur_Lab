package lab.oc;

/** Your handle on the platform: every factory hangs off the session. */
public class Session {
    private final TradingFactory trading = new TradingFactory();
    private final IOFactory io = new IOFactory();
    public TradingFactory getTradingFactory() { return trading; }
    public IOFactory getIOFactory() { return io; }
    public String getUser() { return System.getProperty("user.name", "lab_user"); }
    public void logInfo(String msg) { lab.openjvs.OConsole.print("[OC] " + msg); }
}
