package fm;

import java.sql.*;
import java.util.*;
import java.nio.file.*;

final class Db implements AutoCloseable {
    static final String URL = Boolean.getBoolean("fm.test") ? "jdbc:h2:mem:check;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1" : System.getenv("FM_URL");
    static final boolean LOCAL = URL == null;
    private final Connection connection;

    Db() throws SQLException {
        connection = LOCAL ? DriverManager.getConnection("jdbc:h2:./data/hospital;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","")
            : DriverManager.getConnection(URL,System.getenv("FM_USER"),System.getenv("FM_PASS"));
        connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        connection.setAutoCommit(false);
    }

    void initialize() throws Exception {
        for (String sql : new String(Files.readAllBytes(Paths.get("init.sql")),"UTF-8").split(";"))
            if (!sql.trim().isEmpty()) update(sql);
        commit();
    }

    private PreparedStatement prepare(String sql, Object[] args) throws SQLException {
        PreparedStatement ps = connection.prepareStatement(sql);
        for (int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
        return ps;
    }

    int update(String sql,Object... args) throws SQLException {
        try (PreparedStatement ps=prepare(sql,args)) {
            return ps.executeUpdate();
        }
    }

    List<Map<String,String>> rows(String sql,Object... args) throws SQLException {
        try (PreparedStatement ps=prepare(sql,args); ResultSet rs=ps.executeQuery()) {
            List<Map<String,String>> list=new ArrayList<>();
            ResultSetMetaData meta=rs.getMetaData();
            while (rs.next()) {
                Map<String,String> row=new LinkedHashMap<>();
                for(int i=1;i<=meta.getColumnCount();i++)
                    row.put(meta.getColumnLabel(i).toLowerCase(Locale.ROOT),rs.getString(i));
                list.add(row);
            }
            return list;
        }
    }

    Map<String,String> one(String sql,Object... args) throws SQLException {
        List<Map<String,String>> result=rows(sql,args);
        if(result.isEmpty()) throw new IllegalArgumentException("记录不存在或已失效");
        return result.get(0);
    }

    void commit() throws SQLException { connection.commit(); }
    public void close() throws SQLException {
        try { connection.rollback(); } finally { connection.close(); }
    }
}

