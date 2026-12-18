package com.example.sweetbakery;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Force test connections even in Codespaces with production datasource secrets. */
abstract class IsolatedDatabase {
  @DynamicPropertySource
  static void isolate(DynamicPropertyRegistry properties) {
    String schema = System.getenv("SB_TEST_SCHEMA");
    boolean mysql = schema != null;
    String port = System.getenv("SB_TEST_PORT");
    String password = System.getenv("SB_TEST_PASSWORD");
    if (mysql
        && (!schema.matches("sb_test_[0-9a-f]{16}")
            || port == null
            || !port.matches("[0-9]{1,5}")
            || password == null
            || password.isBlank())) {
      throw new IllegalStateException("Use scripts/test-mysql.sh");
    }
    String url =
        mysql
            ? "jdbc:mysql://127.0.0.1:" + port + "/" + schema + "?allowPublicKeyRetrieval=true"
            : "jdbc:h2:mem:" + java.util.UUID.randomUUID();
    properties.add("spring.datasource.url", () -> url);
    properties.add(
        "spring.datasource.driver-class-name",
        () -> mysql ? "com.mysql.cj.jdbc.Driver" : "org.h2.Driver");
    properties.add("spring.datasource.username", () -> mysql ? "sb_runner" : "sa");
    properties.add("spring.datasource.password", () -> mysql ? password : "");
    properties.add("spring.jpa.hibernate.ddl-auto", () -> mysql ? "update" : "create-drop");
    properties.add("spring.mail.host", () -> "127.0.0.1");
    properties.add("spring.mail.port", () -> 1);
    properties.add("bakery.bootstrap", () -> false);
  }
}
