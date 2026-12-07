// SqliteImport: run ONCE to copy the old SQLite database into MySQL.
// Right-click > Run 'SqliteImport.main()'. The SQLite file is only read, never changed.
// It refuses to run if MySQL already has data, and copies everything or nothing.
package service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.sqlite.SQLiteConfig;

import util.DBManager;

public final class SqliteImport {

    // parents before children, because of the foreign keys
    private static final List<String> TABLES = List.of("Level", "User", "Session", "Subject", "Task", "XpLog",
            "QuestTemplate", "DailyQuest", "Achievement", "UserAchievement", "Guild", "GuildMember", "GuildQuest",
            "OwnedItem");

    private SqliteImport() {}

    public static void main(String[] args) throws SQLException, IOException {
        Path file = Path.of(args.length > 0 ? args[0] : "../prisma/dev.db");
        System.out.println("Copying " + file.toAbsolutePath().normalize() + " into MySQL...");
        System.out.println("Done. Rows copied: " + copy(file));
    }

    /** Copies every table and returns the number of rows. */
    public static int copy(Path sqliteFile) throws SQLException, IOException {
        if (!Files.isRegularFile(sqliteFile)) throw new IOException("No SQLite file at " + sqliteFile.toAbsolutePath());
        DbSetup.createTables();
        SQLiteConfig readOnly = new SQLiteConfig();
        readOnly.setReadOnly(true);
        try (Connection from = readOnly.createConnection("jdbc:sqlite:" + sqliteFile)) {
            return DBManager.transaction(to -> {
                for (String table : TABLES) {
                    if (count(to, table) > 0) {
                        throw new SQLException("MySQL table " + table + " already has rows, so nothing was copied. "
                                + "To start over, drop the database in MySQL (this deletes its data) and run this again.");
                    }
                }
                int total = 0;
                for (String table : TABLES) total += copyTable(from, to, table);
                return total;
            });
        }
    }

    private static int copyTable(Connection from, Connection to, String table) throws SQLException {
        try (ResultSet found = from.getMetaData().getTables(null, null, table, null)) {
            if (!found.next()) return 0; // older database files lack the newest tables
        }
        int rows = 0;
        try (Statement st = from.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM `" + table + "`")) {
            ResultSetMetaData meta = rs.getMetaData();
            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) columns.add("`" + meta.getColumnName(i) + "`");
            String sql = "INSERT INTO `" + table + "` (" + String.join(", ", columns) + ") VALUES ("
                    + String.join(", ", Collections.nCopies(columns.size(), "?")) + ")";
            try (PreparedStatement insert = to.prepareStatement(sql)) {
                while (rs.next()) {
                    for (int i = 1; i <= columns.size(); i++) insert.setObject(i, rs.getObject(i));
                    insert.executeUpdate();
                    rows++;
                }
            }
        }
        if (count(to, table) != rows) throw new SQLException("Row count differs after copying " + table);
        System.out.println("  " + table + ": " + rows);
        return rows;
    }

    private static int count(Connection con, String table) throws SQLException {
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM `" + table + "`")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
