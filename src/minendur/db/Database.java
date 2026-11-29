package minendur.db;

import lab.openjvs.COL_TYPE_ENUM;
import lab.openjvs.OException;
import lab.openjvs.Table;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The MiniEndur "database": one CSV file per table in the data/ folder.
 * Header row declares types, e.g.  tran_num:int,price:double,tran_status:string
 * Simple on purpose, so it runs on any Windows laptop with only a JDK.
 */
public final class Database {
    private static Database instance;
    private final Path dir;
    private final Map<String, Table> tables = new LinkedHashMap<>();

    private Database(Path dir) throws OException {
        this.dir = dir;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.csv")) {
            List<Path> files = new ArrayList<>();
            ds.forEach(files::add);
            Collections.sort(files);
            for (Path p : files) load(p);
        } catch (IOException e) {
            throw new OException("Cannot open data folder " + dir.toAbsolutePath(), e);
        }
    }

    public static synchronized Database get() throws OException {
        if (instance == null) {
            String d = System.getProperty("minendur.data", "data");
            instance = new Database(Paths.get(d));
        }
        return instance;
    }

    public Table table(String name) throws OException {
        Table t = tables.get(name.toLowerCase());
        if (t == null) throw new OException("Unknown table '" + name + "'. Tables: " + tables.keySet());
        return t;
    }
    public Set<String> tableNames() { return tables.keySet(); }

    public synchronized int nextId(String table, String col) throws OException {
        Table t = table(table);
        int max = 0;
        for (int r = 1; r <= t.getNumRows(); r++) max = Math.max(max, t.getInt(col, r));
        return max + 1;
    }

    /** Write a table back to its CSV file. */
    public synchronized void save(String name) throws OException {
        Table t = table(name);
        StringBuilder sb = new StringBuilder();
        for (int c = 1; c <= t.getNumCols(); c++) {
            if (c > 1) sb.append(',');
            sb.append(t.getColName(c)).append(':').append(typeName(t.getColType(c)));
        }
        sb.append('\n');
        for (int r = 1; r <= t.getNumRows(); r++) {
            for (int c = 1; c <= t.getNumCols(); c++) {
                if (c > 1) sb.append(',');
                Object v = t.get(t.getColName(c), r);
                String s = v == null ? "" : (v instanceof Double && ((Double) v) == Math.rint((Double) v) ? String.valueOf(((Double) v).longValue()) : v.toString());
                if (s.contains(",") || s.contains("\"")) s = '"' + s.replace("\"", "\"\"") + '"';
                sb.append(s);
            }
            sb.append('\n');
        }
        try {
            Files.writeString(dir.resolve(name.toLowerCase() + ".csv"), sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new OException("Cannot save " + name, e);
        }
    }

    private void load(Path p) throws OException {
        String name = p.getFileName().toString().replace(".csv", "").toLowerCase();
        try {
            List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            if (lines.isEmpty()) return;
            Table t = Table.tableNew(name);
            String[] header = splitCsv(lines.get(0));
            for (String h : header) {
                String[] nt = h.split(":");
                t.addCol(nt[0].trim(), nt.length > 1 ? parseType(nt[1].trim()) : COL_TYPE_ENUM.COL_STRING);
            }
            for (int i = 1; i < lines.size(); i++) {
                if (lines.get(i).isBlank()) continue;
                String[] v = splitCsv(lines.get(i));
                int r = t.addRow();
                for (int c = 0; c < header.length && c < v.length; c++)
                    if (!v[c].isEmpty()) t.set(t.getColName(c + 1), r, v[c]);
            }
            tables.put(name, t);
        } catch (IOException e) {
            throw new OException("Cannot read " + p, e);
        }
    }

    static String[] splitCsv(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (q) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                else if (ch == '"') q = false;
                else cur.append(ch);
            } else if (ch == '"') q = true;
            else if (ch == ',') { out.add(cur.toString()); cur.setLength(0); }
            else cur.append(ch);
        }
        out.add(cur.toString());
        return out.toArray(new String[0]);
    }
    private static COL_TYPE_ENUM parseType(String s) {
        switch (s.toLowerCase()) {
            case "int": return COL_TYPE_ENUM.COL_INT;
            case "double": return COL_TYPE_ENUM.COL_DOUBLE;
            case "date": return COL_TYPE_ENUM.COL_DATE;
            default: return COL_TYPE_ENUM.COL_STRING;
        }
    }
    private static String typeName(COL_TYPE_ENUM t) {
        switch (t) { case COL_INT: return "int"; case COL_DOUBLE: return "double"; case COL_DATE: return "date"; default: return "string"; }
    }
}
