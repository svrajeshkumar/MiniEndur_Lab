package lab.openjvs;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Console output, like the Endur script console / log. */
public final class OConsole {
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm:ss");
    private OConsole() {}
    public static void oprint(String msg) { System.out.print("[" + LocalTime.now().format(F) + "] " + msg); }
    public static void print(String msg) { oprint(msg + "\n"); }
}
