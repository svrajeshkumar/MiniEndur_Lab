package minendur;

import lab.openjvs.OException;
import lab.openjvs.Table;
import minendur.db.Database;
import minendur.db.MiniSql;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/**
 * MiniEndur - a learning mock of an ETRM development environment.
 * Not affiliated with ION / Openlink. Concepts only; no vendor code.
 */
public final class MiniEndur {
    public static final String BLOTTER_SQL =
        "SELECT deal_tracking_num, tran_num, version_number, tran_status, toolset, ins_type, buy_sell, " +
        "external_bunit, internal_portfolio, position, unit, price, currency FROM ab_tran WHERE current_flag = 1 ORDER BY deal_tracking_num";

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { batch(args); return; }
        banner();
        Scanner in = new Scanner(System.in);
        while (true) {
            System.out.println("\n 1) Trade blotter (current versions)   2) Deal history (all versions)");
            System.out.println(" 3) Run SQL                            4) Run a script");
            System.out.println(" 5) Book a quick power deal            6) Validate a deal (tran_num)");
            System.out.println(" 7) Reset lab data                     0) Exit");
            System.out.print("MiniEndur> ");
            if (!in.hasNextLine()) return;
            String c = in.nextLine().trim();
            try {
                switch (c) {
                    case "1": sql(BLOTTER_SQL); break;
                    case "2": System.out.print("deal_tracking_num: "); history(Integer.parseInt(in.nextLine().trim())); break;
                    case "3": System.out.print("SQL> "); sql(in.nextLine()); break;
                    case "4": System.out.print("Script class (e.g. Day01_HelloJvs): "); ScriptRunner.run(in.nextLine().trim()); break;
                    case "5": quickBook(in); break;
                    case "6": System.out.print("tran_num: "); TradeService.process(Integer.parseInt(in.nextLine().trim()), "Validated"); System.out.println("Validated."); break;
                    case "7": reset(); break;
                    case "0": return;
                    default: System.out.println("Choose 0-7");
                }
            } catch (OException | RuntimeException e) {
                System.out.println("ERROR: " + e.getMessage());
            }
        }
    }

    static void batch(String[] a) throws Exception {
        switch (a[0].toLowerCase()) {
            case "blotter": sql(BLOTTER_SQL); break;
            case "sql": sql(String.join(" ", Arrays.copyOfRange(a, 1, a.length))); break;
            case "history": history(Integer.parseInt(a[1])); break;
            case "run": for (int i = 1; i < a.length; i++) ScriptRunner.run(a[i]); break;
            case "reset": reset(); break;
            default: System.out.println("Usage: blotter | sql <query> | history <deal> | run <ScriptClass>... | reset");
        }
    }

    static void sql(String q) throws OException {
        Table t = MiniSql.run(Database.get(), q);
        try { t.viewTable(); } finally { t.destroy(); }
    }

    static void history(int deal) throws OException {
        sql("SELECT deal_tracking_num, tran_num, ins_num, version_number, current_flag, tran_status, position, price " +
            "FROM ab_tran WHERE deal_tracking_num = " + deal + " ORDER BY tran_num");
    }

    static void quickBook(Scanner in) throws OException {
        System.out.print("Buy/Sell: "); String bs = in.nextLine().trim();
        System.out.print("MWh: "); String mwh = in.nextLine().trim();
        System.out.print("Price EUR/MWh: "); String px = in.nextLine().trim();
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("toolset", "Commodity"); d.put("ins_type", "PWR-PHYS-FWD"); d.put("buy_sell", bs);
        d.put("internal_bunit", "NS POWER TRADING - BU"); d.put("external_bunit", "ATLAS POWER - BU");
        d.put("internal_portfolio", "NS_PWR_DE_FLOW"); d.put("trader", System.getProperty("user.name", "lab_user"));
        d.put("start_date", "2027-05-01"); d.put("end_date", "2027-05-31");
        d.put("position", mwh); d.put("unit", "MWh"); d.put("price", px); d.put("currency", "EUR"); d.put("location", "DE-LU Base");
        int tn = TradeService.book(d, "New");
        System.out.println("Booked deal " + tn + " in status New. Use option 6 to validate it.");
    }

    static void reset() throws IOException {
        Path data = Paths.get(System.getProperty("minendur.data", "data"));
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(data.resolve("seed"), "*.csv")) {
            for (Path p : ds) Files.copy(p, data.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        }
        System.out.println("Lab data reset to the NorthStar Energy seed. Restart MiniEndur to reload.");
    }

    static void banner() {
        System.out.println("==============================================================");
        System.out.println("  MiniEndur Lab  |  ETRM Unlocked  |  NorthStar Energy (fictional)");
        System.out.println("  Learning mock of OpenJVS & OpenComponents concepts. Not vendor code.");
        System.out.println("==============================================================");
    }
}
