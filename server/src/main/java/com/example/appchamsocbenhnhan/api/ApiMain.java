package com.example.appchamsocbenhnhan.api;

import com.example.appchamsocbenhnhan.core.db.Db;
import com.example.appchamsocbenhnhan.core.db.DbConfig;

public final class ApiMain {

    private ApiMain() {
    }

    public static void main(String[] args) throws Exception {
        DbConfig cfg = new DbConfig(
                require("HOMECARE_DB_HOST"),
                Integer.parseInt(requireOr("HOMECARE_DB_PORT", "1433")),
                System.getenv().getOrDefault("HOMECARE_DB_INSTANCE", ""),
                require("HOMECARE_DB_NAME"),
                require("HOMECARE_DB_USER"),
                require("HOMECARE_DB_PASSWORD"),
                Boolean.parseBoolean(requireOr("HOMECARE_DB_SSL", "false")));
        Db.init(cfg);

        int port = Integer.parseInt(requireOr("HOMECARE_API_PORT", "8443"));
        ApiServer server = new ApiServer();
        server.start(port);

        System.out.println("May chu API dang chay o cong " + server.port());
        System.out.println("Ket noi CSDL: " + cfg);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Dang dung may chu API...");
            server.stop();
        }));
    }

    private static String require(String name) {
        String v = System.getenv(name);
        if (v == null || v.trim().isEmpty()) {
            throw new IllegalStateException(
                    "Thieu bien moi truong " + name + ". May chu khong khoi dong voi "
                  + "cau hinh mac dinh: chay bang mac dinh la cach am tham noi vao cơ so "
                  + "du lieu sai, hoac chay voi mat khau mau ai cung biet.");
        }
        return v;
    }

    private static String requireOr(String name, String fallback) {
        String v = System.getenv(name);
        return v == null || v.trim().isEmpty() ? fallback : v;
    }
}
