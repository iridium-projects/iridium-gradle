package cc.asylum.iridium;

import cc.asylum.iridium.config.Config;
import cc.asylum.iridium.core.config.ConfigInitializer;
import cc.asylum.iridium.web.Iridium;

import java.util.ServiceLoader;

/**
 * Command-line entry point that boots the Iridium server.
 */
public final class Main {

  private Main() {
  }

  /**
   * Prepares configuration and starts the server on the configured host and
   * port.
   *
   * @param args the command-line arguments
   */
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
