package com.example.appchamsocbenhnhan.core.db;

public final class DbConfig {

    public final String host;
    public final int port;
    public final String instance;
    public final String database;
    public final String user;
    public final String password;
    public final boolean useSsl;

    public DbConfig(String host, int port, String instance, String database,
                    String user, String password, boolean useSsl) {
        this.host = host;
        this.port = port;
        this.instance = instance;
        this.database = database;
        this.user = user;
        this.password = password;
        this.useSsl = useSsl;
    }

    public String jdbcUrl() {
        return "jdbc:jtds:sqlserver://" + host + ":" + port + "/" + database;
    }

    @Override
    public String toString() {
        return "DbConfig{" + host + ":" + port
                + (instance == null || instance.isEmpty() ? "" : "\\" + instance)
                + "/" + database + ", user=" + user + ", ssl=" + useSsl + "}";
    }
}
