package cc.asylum.iridium;

import cc.asylum.iridium.config.Config;
import cc.asylum.iridium.core.config.ConfigInitializer;
import cc.asylum.iridium.web.Iridium;

import java.util.ServiceLoader;

public final class Main {

  private Main() {
  }

  static void main(final String[] args) {
    ServiceLoader.load(ConfigInitializer.class)
      .findFirst()
      .ifPresent(initializer -> initializer.prepare(args));

    final String host = Config.string("iridium.server.host", "0.0.0.0")
      .unwrap();

    final int port = Config.integer("iridium.server.port", 8080)
      .unwrap();

    Iridium.run(host, port, args);
  }
}
